package com.likecommunity.service;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.likecommunity.common.enums.ResultCode;
import com.likecommunity.common.exception.BizException;
import com.likecommunity.entity.ProductCategory;
import com.likecommunity.entity.ProductSku;
import com.likecommunity.entity.ProductSpu;
import com.likecommunity.mapper.ProductCategoryMapper;
import com.likecommunity.mapper.ProductSkuMapper;
import com.likecommunity.mapper.ProductSpuMapper;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Service
public class ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);

    private final ProductCategoryMapper categoryMapper;
    private final ProductSpuMapper spuMapper;
    private final ProductSkuMapper skuMapper;
    private final RedisTemplate<String, Object> redisTemplate;
    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;

    private static final String CACHE_CATEGORY_TREE = "cache:category:tree";
    private static final String CACHE_PRODUCT_DETAIL_PREFIX = "cache:product:detail:";
    private static final String CACHE_SKU_PREFIX = "cache:sku:";
    private static final String STOCK_KEY_PREFIX = "stock:sku:";

    private static final String DEDUCT_STOCK_LUA =
            "local key = KEYS[1] " +
            "local qty = tonumber(ARGV[1]) " +
            "local stock = tonumber(redis.call('get', key) or '0') " +
            "if stock >= qty then " +
            "  redis.call('decrby', key, qty) " +
            "  return 1 " +
            "else " +
            "  return 0 " +
            "end";

    public ProductService(ProductCategoryMapper categoryMapper, ProductSpuMapper spuMapper,
                               ProductSkuMapper skuMapper, RedisTemplate<String, Object> redisTemplate,
                               StringRedisTemplate stringRedisTemplate, ObjectMapper objectMapper) {
        this.categoryMapper = categoryMapper;
        this.spuMapper = spuMapper;
        this.skuMapper = skuMapper;
        this.redisTemplate = redisTemplate;
        this.stringRedisTemplate = stringRedisTemplate;
        this.objectMapper = objectMapper;
    }

    
    public List<ProductCategory> getCategoryTree() {
        Object cached = redisTemplate.opsForValue().get(CACHE_CATEGORY_TREE);
        if (cached != null) {
            log.debug("分类树命中缓存");
            return (List<ProductCategory>) cached;
        }

        List<ProductCategory> all = categoryMapper.selectList(
                new LambdaQueryWrapper<ProductCategory>().eq(ProductCategory::getStatus, 1)
                        .orderByAsc(ProductCategory::getSortOrder));

        Map<Long, List<ProductCategory>> parentMap = all.stream()
                .collect(Collectors.groupingBy(ProductCategory::getParentId));
        List<ProductCategory> tree = buildTree(0L, parentMap);

        redisTemplate.opsForValue().set(CACHE_CATEGORY_TREE, tree,
                Duration.ofMinutes(30 + new Random().nextInt(10)));
        return tree;
    }

    private List<ProductCategory> buildTree(Long parentId, Map<Long, List<ProductCategory>> parentMap) {
        List<ProductCategory> children = parentMap.get(parentId);
        if (children == null) return Collections.emptyList();
        for (ProductCategory child : children) {
            child.setChildren(buildTree(child.getId(), parentMap));
        }
        return children;
    }

    
    public Page<ProductSpu> getProductPage(int page, int size, Long categoryId, String keyword) {
        // 列表查询组合太多，缓存命中率低。详情缓存已有，列表等后面上 ES
        LambdaQueryWrapper<ProductSpu> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ProductSpu::getStatus, 1);
        if (categoryId != null) wrapper.eq(ProductSpu::getCategoryId, categoryId);
        if (StrUtil.isNotBlank(keyword)) wrapper.like(ProductSpu::getName, keyword);
        wrapper.orderByDesc(ProductSpu::getCreateTime);

        Page<ProductSpu> result = spuMapper.selectPage(new Page<>(page, size), wrapper);
        // 列表页也需要展示价格，每个SPU挂第一个SKU
        for (ProductSpu spu : result.getRecords()) {
            List<ProductSku> skus = skuMapper.selectList(
                    new LambdaQueryWrapper<ProductSku>().eq(ProductSku::getSpuId, spu.getId())
                            .eq(ProductSku::getStatus, 1).last("limit 1"));
            spu.setSkuList(skus);
        }
        return result;
    }

    
    public ProductSpu getProductDetail(Long spuId) {
        String cacheKey = CACHE_PRODUCT_DETAIL_PREFIX + spuId;
        Object cached = redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            log.debug("商品详情命中缓存: spuId={}", spuId);
            return (ProductSpu) cached;
        }

        ProductSpu spu = spuMapper.selectById(spuId);
        if (spu == null || spu.getStatus() == 0) {
            throw new BizException(ResultCode.PRODUCT_NOT_EXIST);
        }

        List<ProductSku> skuList = skuMapper.selectList(
                new LambdaQueryWrapper<ProductSku>().eq(ProductSku::getSpuId, spuId)
                        .eq(ProductSku::getStatus, 1));
        spu.setSkuList(skuList);

        ProductCategory category = categoryMapper.selectById(spu.getCategoryId());
        if (category != null) spu.setCategoryName(category.getName());

        redisTemplate.opsForValue().set(cacheKey, spu, Duration.ofMinutes(10));
        return spu;
    }

    
    public ProductSku getSkuDetail(Long skuId) {
        String cacheKey = CACHE_SKU_PREFIX + skuId;
        Object cached = redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) return (ProductSku) cached;

        ProductSku sku = skuMapper.selectById(skuId);
        if (sku == null) throw new BizException(ResultCode.SKU_NOT_EXIST);

        redisTemplate.opsForValue().set(cacheKey, sku, Duration.ofMinutes(5));
        return sku;
    }

    
    public boolean deductStock(Long skuId, int quantity) {
        String stockKey = STOCK_KEY_PREFIX + skuId;
        String stockStr = stringRedisTemplate.opsForValue().get(stockKey);
        if (stockStr == null) {
            ProductSku sku = skuMapper.selectById(skuId);
            if (sku == null) throw new BizException(ResultCode.SKU_NOT_EXIST);
            stringRedisTemplate.opsForValue().set(stockKey, String.valueOf(sku.getAvailableStock()),
                    30, TimeUnit.MINUTES);
        }

        DefaultRedisScript<Long> script = new DefaultRedisScript<>(DEDUCT_STOCK_LUA, Long.class);
        Long result = stringRedisTemplate.execute(script, Collections.singletonList(stockKey), String.valueOf(quantity));

        boolean success = result != null && result == 1;
        if (success) {
            int rows = skuMapper.deductStock(skuId, quantity);
            if (rows == 0) {
                stringRedisTemplate.opsForValue().increment(stockKey, quantity);
                return false;
            }
            log.info("库存扣减成功: skuId={}, quantity={}", skuId, quantity);
        }
        return success;
    }

    
    public void releaseStock(Long skuId, int quantity) {
        String stockKey = STOCK_KEY_PREFIX + skuId;
        stringRedisTemplate.opsForValue().increment(stockKey, quantity);
        skuMapper.releaseLockedStock(skuId, quantity);
        log.info("库存释放: skuId={}, quantity={}", skuId, quantity);
    }
}
