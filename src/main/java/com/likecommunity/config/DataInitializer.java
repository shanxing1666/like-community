package com.likecommunity.config;

import cn.hutool.core.util.RandomUtil;
import com.likecommunity.entity.*;
import com.likecommunity.mapper.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);
    private static final String INIT_FLAG_KEY = "init:data:flag";

    private final UserMapper userMapper;
    private final ProductCategoryMapper categoryMapper;
    private final ProductSpuMapper spuMapper;
    private final ProductSkuMapper skuMapper;
    private final CouponTemplateMapper couponTemplateMapper;
    private final StringRedisTemplate stringRedisTemplate;
    private final BCryptPasswordEncoder passwordEncoder;

    public DataInitializer(UserMapper userMapper, ProductCategoryMapper categoryMapper,
                            ProductSpuMapper spuMapper, ProductSkuMapper skuMapper,
                            CouponTemplateMapper couponTemplateMapper,
                            StringRedisTemplate stringRedisTemplate,
                            BCryptPasswordEncoder passwordEncoder) {
        this.userMapper = userMapper;
        this.categoryMapper = categoryMapper;
        this.spuMapper = spuMapper;
        this.skuMapper = skuMapper;
        this.couponTemplateMapper = couponTemplateMapper;
        this.stringRedisTemplate = stringRedisTemplate;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        Boolean exists = stringRedisTemplate.hasKey(INIT_FLAG_KEY);
        if (Boolean.TRUE.equals(exists)) {
            log.info("测试数据已存在，跳过初始化");
            return;
        }

        log.info("========== 开始初始化测试数据 ==========");
        try {
            initUsers();
            initCategories();
            initProducts();
            initCouponTemplates();
            stringRedisTemplate.opsForValue().set(INIT_FLAG_KEY, "1");
            log.info("========== 测试数据初始化完成 ==========");
            log.info("测试账号: 13800138000/123456  管理员: 13900139000/admin123");
        } catch (Exception e) {
            log.error("测试数据初始化异常", e);
        }
    }

    private void initUsers() {
        if (userMapper.selectCount(null) > 0) return;
        User user = new User();
        user.setPhone("13800138000");
        user.setPassword(passwordEncoder.encode("123456"));
        user.setNickname("测试用户");
        user.setRole(0);
        user.setStatus(1);
        user.setLastLoginTime(LocalDateTime.now());
        userMapper.insert(user);

        User admin = new User();
        admin.setPhone("13900139000");
        admin.setPassword(passwordEncoder.encode("admin123"));
        admin.setNickname("管理员");
        admin.setRole(2);
        admin.setStatus(1);
        admin.setLastLoginTime(LocalDateTime.now());
        userMapper.insert(admin);
    }

    private void initCategories() {
        if (categoryMapper.selectCount(null) > 0) return;
        String[][] data = {
                {"1", "生鲜果蔬", "0"}, {"2", "休闲零食", "0"}, {"3", "日用百货", "0"},
                {"4", "时令水果", "1"}, {"5", "新鲜蔬菜", "1"}, {"6", "肉禽蛋奶", "1"},
                {"7", "坚果炒货", "2"}, {"8", "饼干糕点", "2"},
        };
        for (String[] d : data) {
            ProductCategory c = new ProductCategory();
            c.setName(d[1]);
            c.setParentId(Long.parseLong(d[2]));
            c.setSortOrder(0);
            c.setStatus(1);
            categoryMapper.insert(c);
        }
    }

    private void initProducts() {
        if (spuMapper.selectCount(null) > 0) return;
        String[][] products = {
                {"红富士苹果5斤装", "4", "新鲜采摘红富士苹果,脆甜多汁,产地直发", "89.00"},
                {"有机西兰花500g", "5", "有机种植西兰花,绿色健康,营养丰富", "49.00"},
                {"原味核桃仁500g", "7", "精选云南大核桃,手工去壳,原味烘焙", "29.90"},
                {"特仑苏纯牛奶12盒", "6", "特仑苏纯牛奶250ml*12盒整箱", "59.90"},
                {"坚果大礼包1088g", "7", "每日坚果混合装,7种坚果组合,年货送礼", "128.00"},
                {"洗衣液3kg装", "3", "蓝月亮深层洁净洗衣液,持久留香", "39.90"},
        };

        for (String[] p : products) {
            ProductSpu spu = new ProductSpu();
            spu.setName(p[0]);
            spu.setCategoryId(Long.parseLong(p[1]));
            spu.setDescription(p[2]);
            spu.setMainImage(""); // 前端用emoji+渐变色展示，不依赖外部图片
            spu.setStatus(1);
            spuMapper.insert(spu);

            ProductSku sku1 = new ProductSku();
            sku1.setSpuId(spu.getId()); sku1.setSkuName("标准装");
            sku1.setPrice(new BigDecimal(p[3])); sku1.setStock(100 + RandomUtil.randomInt(50));
            sku1.setLockedStock(0); sku1.setStatus(1); skuMapper.insert(sku1);

            ProductSku sku2 = new ProductSku();
            sku2.setSpuId(spu.getId()); sku2.setSkuName("超值装");
            sku2.setPrice(new BigDecimal(p[3]).multiply(new BigDecimal("1.3")));
            sku2.setStock(80 + RandomUtil.randomInt(30));
            sku2.setLockedStock(0); sku2.setStatus(1); skuMapper.insert(sku2);
        }
    }

    private void initCouponTemplates() {
        if (couponTemplateMapper.selectCount(null) > 0) return;
        createTemplate("新人满减券", CouponTemplate.TYPE_FULL_REDUCTION,
                new BigDecimal("100"), new BigDecimal("20"), null, 1000);
        createTemplate("全场折扣券", CouponTemplate.TYPE_DISCOUNT,
                new BigDecimal("50"), new BigDecimal("0.15"), new BigDecimal("30"), 500);
        createTemplate("包邮券", CouponTemplate.TYPE_FREE_SHIPPING,
                BigDecimal.ZERO, new BigDecimal("8"), null, 200);
    }

    private void createTemplate(String name, int type, BigDecimal threshold,
                                 BigDecimal value, BigDecimal maxDiscount, int total) {
        CouponTemplate t = new CouponTemplate();
        t.setName(name); t.setType(type);
        t.setThreshold(threshold); t.setDiscountValue(value);
        t.setMaxDiscount(maxDiscount); t.setTotalCount(total);
        t.setReceivedCount(0); t.setUsedCount(0);
        t.setPerUserLimit(1); t.setValidDays(7);
        t.setStartTime(LocalDateTime.now().minusDays(1));
        t.setEndTime(LocalDateTime.now().plusDays(30));
        t.setStatus(1);
        couponTemplateMapper.insert(t);
    }
}
