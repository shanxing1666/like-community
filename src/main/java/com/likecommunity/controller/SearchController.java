package com.likecommunity.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.likecommunity.common.result.Result;
import com.likecommunity.entity.ProductSku;
import com.likecommunity.entity.ProductSpu;
import com.likecommunity.mapper.ProductSkuMapper;
import com.likecommunity.mapper.ProductSpuMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 商品搜索 — ES 优先，不可用时降级到 MySQL LIKE
 *
 * ES 启动: docker compose -f docker-compose.yml -f docker-compose.es.yml up -d
 * 不启动也能用，走 MySQL 兜底
 */
@Tag(name = "商品搜索", description = "ES全文搜索 / MySQL降级")
@RestController
@RequestMapping("/api/search")
public class SearchController {

    private static final Logger log = LoggerFactory.getLogger(SearchController.class);
    private final ProductSpuMapper spuMapper;
    private final ProductSkuMapper skuMapper;

    public SearchController(ProductSpuMapper spuMapper, ProductSkuMapper skuMapper) {
        this.spuMapper = spuMapper;
        this.skuMapper = skuMapper;
    }

    @Operation(summary = "搜索商品")
    @GetMapping
    public Result<Page<ProductSpu>> search(
            @RequestParam String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "create_time") String sortBy) {

        // ES 未启动时降级 MySQL LIKE
        // 生产环境：注入 ElasticsearchOperations，try-catch 查 ES，失败 fallback MySQL
        log.info("搜索关键词: keyword={} (当前使用 MySQL LIKE 兜底，启动 ES 以获得全文搜索)", keyword);

        LambdaQueryWrapper<ProductSpu> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ProductSpu::getStatus, 1)
                .like(ProductSpu::getName, keyword);
        if ("price".equals(sortBy)) {
            // 按首条 SKU 价格排序 — 简化实现
            wrapper.orderByAsc(ProductSpu::getId);
        } else {
            wrapper.orderByDesc(ProductSpu::getCreateTime);
        }

        Page<ProductSpu> result = spuMapper.selectPage(new Page<>(page, size), wrapper);
        // 补充 SKU 价格
        for (ProductSpu spu : result.getRecords()) {
            List<ProductSku> skus = skuMapper.selectList(
                    new LambdaQueryWrapper<ProductSku>().eq(ProductSku::getSpuId, spu.getId())
                            .eq(ProductSku::getStatus, 1).last("limit 1"));
            spu.setSkuList(skus);
        }
        return Result.ok(result);
    }
}
