# like-community

社区团购平台 — 前后端一体，从用户下单到后台履约全链路。

## 技术栈

后端 Spring Boot 3.3.5 / MyBatis-Plus 3.5.7 / MySQL 8 / Redis 7 / Java 21+

前端 Vue3 + Element Plus + Axios，单 HTML 文件零构建，CDN 加载，`resources/static/` 下由 Spring Boot 托管。

## 截图

> GitHub 上打开可以看到下面 Mermaid 渲染的 ER 图和架构图。
> 实际运行截图请启动项目后访问 http://localhost:8080 体验。

| 首页 | 购物车 | 领券中心 | 我的订单 |
|------|--------|---------|---------|
| ![首页](docs/screenshots/home.png) | ![购物车](docs/screenshots/cart.png) | ![领券](docs/screenshots/coupon.png) | ![订单](docs/screenshots/orders.png) |

## 数据库 ER 图

```mermaid
erDiagram
    User ||--o{ OrderInfo : "下单"
    User ||--o{ UserCoupon : "领券"
    OrderInfo ||--|{ OrderItem : "包含"
    OrderItem }|--|| ProductSku : "关联"
    ProductSpu ||--|{ ProductSku : "拥有"
    ProductSpu }o--|| ProductCategory : "归属"
    ProductCategory ||--o{ ProductCategory : "父子"
    CouponTemplate ||--o{ UserCoupon : "发放"
    UserCoupon }o--|| OrderInfo : "核销"

    User {
        bigint id PK "用户ID"
        varchar phone UK "手机号"
        varchar password "BCrypt加密"
        varchar nickname "昵称"
        tinyint role "0用户 1团长 2管理员"
        tinyint status "0禁用 1正常"
    }

    ProductCategory {
        bigint id PK "分类ID"
        varchar name "分类名"
        bigint parent_id "父分类(递归树)"
        int sort_order "排序"
    }

    ProductSpu {
        bigint id PK "SPU ID"
        varchar name "商品名"
        bigint category_id FK "分类ID"
        text description "描述"
        varchar main_image "主图"
        tinyint status "0下架 1上架"
    }

    ProductSku {
        bigint id PK "SKU ID"
        bigint spu_id FK "SPU ID"
        varchar sku_name "规格名"
        decimal price "价格"
        int stock "库存"
        int locked_stock "锁定库存"
    }

    OrderInfo {
        bigint id PK "订单ID"
        varchar order_no UK "订单号(雪花ID)"
        bigint user_id FK "用户ID"
        decimal total_amount "总金额"
        decimal discount_amount "优惠金额"
        decimal pay_amount "实付"
        tinyint status "0待付1已付2发货3完成4取消5退款"
        bigint coupon_id FK "核销券ID"
        varchar status_note "状态备注"
        datetime expire_time "支付截止(30min)"
    }

    OrderItem {
        bigint id PK "明细ID"
        bigint order_id FK "订单ID"
        bigint sku_id FK "SKU ID"
        varchar product_name "商品快照"
        decimal price "购买单价"
        int quantity "数量"
    }

    CouponTemplate {
        bigint id PK "模板ID"
        varchar name "券名"
        tinyint type "1满减2折扣3运费"
        decimal threshold "满减门槛"
        decimal discount_value "优惠值"
        int total_count "发行量"
        int received_count "已领量"
        int valid_days "有效天数"
    }

    UserCoupon {
        bigint id PK "券ID"
        bigint template_id FK "模板ID"
        bigint user_id FK "用户ID"
        tinyint status "0未用1已用2过期"
        bigint used_order_id "核销订单"
        datetime expire_time "过期时间"
    }
```

## 系统架构

```mermaid
graph TB
    subgraph 客户端
        H5["🛒 Vue3 前端<br/>Element Plus · Axios<br/>响应式 · 组件化"]
        API_DOC["📋 Swagger<br/>doc.html"]
    end

    subgraph 网关层
        JWT["🔐 JwtInterceptor<br/>Token校验 · ThreadLocal上下文"]
        CORS["🌐 CORS配置<br/>dev宽松 · prod限制"]
        TRACE["🔍 TraceIdFilter<br/>MDC追踪 · 响应头透传"]
    end

    subgraph 业务层
        CTRL["📡 Controller<br/>User · Product · Order · Coupon"]
        SV_ORDER["⭐ 订单服务 (拆分4个)<br/>Create · Pay · Cancel · Query<br/>幂等 · 状态机 · 事件日志"]
        SV_PROD["ProductService<br/>分类树 · 列表(含SKU价格)<br/>详情缓存 · Lua库存"]
        SV_COUPON["CouponService<br/>领券限流 · 策略调度<br/>满减 │ 折扣 │ 运费"]
        SV_USER["UserService<br/>登录 · 注册 · JWT双Token"]
    end

    subgraph 消息队列
        KAFKA["📨 Kafka<br/>order-events topic<br/>异步解耦 · 事件溯源"]
    end

    subgraph 数据层
        MYSQL[("🗄️ MySQL 8<br/>8表 · 索引 · 事务<br/>乐观锁 · 逻辑删除")]
        REDIS[("⚡ Redis 7<br/>库存Lua · 幂等Key<br/>分类缓存 · 验证码<br/>领券限流 · ZSet超时追踪")]
    end

    subgraph 运维
        HEALTH["💚 Actuator<br/>health · info"]
        SHUTDOWN["🛑 Graceful Shutdown<br/>15s等待请求处理完"]
        PROFILES["📂 Profile分离<br/>dev · prod<br/>logback按环境切换"]
    end

    H5 --> JWT
    API_DOC --> JWT
    JWT --> CORS
    CORS --> TRACE
    TRACE --> CTRL

    CTRL --> SV_ORDER
    CTRL --> SV_PROD
    CTRL --> SV_COUPON
    CTRL --> SV_USER

    SV_ORDER --> MYSQL
    SV_ORDER --> REDIS
    SV_ORDER -->|事件| KAFKA
    SV_ORDER -.->|策略模式| SV_COUPON
    SV_PROD --> MYSQL
    SV_PROD --> REDIS
    SV_COUPON --> MYSQL
    SV_COUPON --> REDIS
    SV_USER --> MYSQL
    SV_USER --> REDIS
    KAFKA -->|消费| SV_ORDER

    MYSQL -.-> HEALTH
    REDIS -.-> HEALTH
    HEALTH --> SHUTDOWN
```

## 跑起来

**方式一：Docker 全栈启动（推荐）**

```bash
# 1. 启动 MySQL + Redis + Kafka
docker compose up -d

# 2. 启动应用
mvn spring-boot:run
```

**方式二：本地环境**

```bash
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS like_community DEFAULT CHARSET utf8mb4"
mvn spring-boot:run
```

IDEA 里直接跑 `LikeCommunityApplication.main()`，`application.yml` 已配默认 dev profile。

**运行测试**

```bash
mvn test -Dtest=OrderServiceTest   # 14 个用例，2 秒跑完
```

首次启动自动建测试数据：

| 角色 | 手机号 | 密码 |
|------|--------|------|
| 用户 | 13800138000 | 123456 |
| 管理员 | 13900139000 | admin123 |

## 入口

| 地址 | 谁用 | 说明 |
|------|------|------|
| `http://localhost:8080` | 用户 | 手机端 H5，完整购物流程 |
| `http://localhost:8080/doc.html` | 开发者 | Swagger 接口文档 |
| `http://localhost:8080/actuator/health` | 运维 | 健康检查 |
| `POST /api/dev/reset` | 测试 | 重置测试数据（清订单+退券+清Redis，免登录） |

## H5 功能 (Vue3 + Element Plus)

### 首页
- 分类横向滑动筛选，商品双列网格展示
- 每个商品按名称匹配 emoji + 渐变色卡片（🍎苹果红色底、🥦西兰花绿色底…），零外部图片依赖
- 点商品自动加入购物车，底部栏实时更新（响应式绑定，数据变 UI 自动刷新）

### 领券中心
- 底部悬浮 🎫 按钮或头部入口，弹窗展示所有可领券模板
- 已领的置灰，一键领取带令牌桶限流

### 购物车 & 下单
- Element Plus Dialog 弹窗展示购物车，加减数量
- 确认订单页：收货地址可编辑、选择优惠券核销、idempotencyKey 幂等防重复提交
- Axios 拦截器自动带 JWT Token，不用手动拼 header

### 个人资料
- 点头像进入，Element Plus Form 表单编辑昵称/手机号/地址，存 localStorage
- 未登录时在此页面登录，测试账号已预填

### 我的订单
- 顶部 Tab 切换到订单列表，Element Plus Tag 彩色状态标签
- 关联后端 `[ORDER_EVENT]` 结构化日志，方便排查

## H5 走一遍

1. 打开 `http://localhost:8080` → 点右上角头像登录
2. 浏览商品，横向滑分类，点苹果卡片 → 🛒购物车 +1
3. 点底部 🎫 悬浮按钮 → 领券中心领一张满减券
4. 点「去结算」→ 确认地址（默认广州番禺区南村万博0101）、选优惠券
5. 点「确认下单」→ 订单创建，切到「我的订单」Tab 查看
6. 点头像 → 改地址、改昵称 → 保存
7. 点头像 → 「🧹 重置测试数据」→ 清空订单/优惠券/Redis，恢复初始状态

## API

```
POST /api/user/login           密码登录
GET  /api/user/me              当前用户信息

GET  /api/product/category/tree   分类树
GET  /api/product/page            分页列表（带首条SKU价格）
GET  /api/product/detail/{id}     商品详情+全部SKU
GET  /api/product/sku/{id}        SKU实时库存

POST /api/order/create            下单（idempotencyKey幂等）
POST /api/order/pay/{orderNo}     支付（幂等）
POST /api/order/cancel/{orderNo}  取消（退库存+退券）
GET  /api/order/detail/{orderNo}  订单详情
GET  /api/order/page              我的订单

POST /api/coupon/receive          领券（令牌桶限流）
GET  /api/coupon/available        可用券列表
GET  /api/coupon/template/page    券模板

秒杀    GET  /api/seckill/activities     秒杀活动列表
       POST /api/seckill/{id}            执行秒杀
       GET  /api/seckill/stock/{id}      Redis实时库存

搜索    GET  /api/search?keyword=xx      商品搜索（ES/MySQL）

管理    GET  /api/admin/orders           全部订单（需order:list_all权限）
```

## Kafka 事件驱动

```bash
# 启动 Kafka（KRaft 模式，无需 Zookeeper）
docker compose up -d
```

架构：

```
订单创建 → OrderEventProducer.sendCreated()
              ↓
         Kafka "order-events"
              ↓
     OrderEventConsumer.handle()
     ├─ CREATED  → Redis ZSet 记录超时 (score=过期时间戳)
     ├─ PAID     → Redis ZSet 移除
     └─ CANCELLED → Redis ZSet 移除

定时任务 @Scheduled 30s
  → ZRANGEBYSCORE order:expiry:zset 0 now  (O(log N)，不扫MySQL)
  → 逐个取消 + 发 CANCELLED 事件
```

| 组件 | 文件 | 职责 |
|------|------|------|
| Producer | `event/OrderEventProducer.java` | 订单事件写入 Kafka |
| Consumer | `event/OrderEventConsumer.java` | 消费事件，维护 Redis ZSet |
| Event | `event/OrderEvent.java` | CREATED / PAID / CANCELLED |

**对比旧方案**：原来 `@Scheduled` 扫 `order_info` 表 `WHERE status=0 AND expire_time < now()`，订单量上来后是大表慢查询。现在走 Redis ZSet 的 `ZRANGEBYSCORE`，时间复杂度 O(log N + M)，百万级订单也不怕。

## 测试

```bash
mvn test -Dtest=OrderServiceTest
```

14 个用例覆盖订单核心流程，全 Mock 不依赖 MySQL/Redis，2 秒跑完。

## RBAC 权限系统

4 张表：`sys_role` / `sys_menu` / `sys_role_menu` / `sys_user_role`

```
用户 → sys_user_role → sys_role → sys_role_menu → sys_menu.permission_code
```

- `@CheckPermission("order:list_all")` 注解 + AOP 自动校验
- 管理员 (`13900139000`) 可查看全部订单：`GET /api/admin/orders`
- `SysRoleMapper.findPermissionsByUserId()` 一次 SQL 查出用户所有权限

## 秒杀

**对抗 10000 人抢 100 件的高并发架构：**

```
用户请求 → 令牌桶限流(1人1件)
         → Redis Lua 原子扣库存
            ├─ 成功 → 写入 Redis 队列 → Kafka → 异步建单
            └─ 失败 → 返回"已抢完"或"已参与"
```

| 层 | 技术 | 作用 |
|----|------|------|
| 前端 | 倒计时 + 抢购按钮 | 秒杀开始前禁用 |
| 网关 | `seckill:user:{id}` SET 去重 | 每人限购1件 |
| 库存 | `seckill:stock:{id}` Lua 原子扣 | Redis 单线程保证无超卖 |
| 削峰 | Redis List → Kafka | 下单异步化，不阻塞主流程 |
| 落库 | 消费者异步建单 | 削峰填谷 |

API：`GET /api/seckill/activities` | `POST /api/seckill/{id}` | `GET /api/seckill/stock/{id}`

## ElasticSearch 商品搜索

ES 可选 — 启动 ES 获得全文搜索+高亮，未启动自动降级 MySQL LIKE。

```bash
# 可选启动 ES
docker compose -f docker-compose.yml -f docker-compose.es.yml up -d
```

API：`GET /api/search?keyword=苹果&sortBy=price`



```
OrderServiceTest (拆分后 14 用例)
├── OrderCreateService (4)
│   ├── 正常下单
│   ├── 库存不足抛异常
│   ├── 幂等命中返回已有订单
│   └── 优惠券核销 — 满减策略计算折扣
├── OrderPayService (4)
│   ├── 正常支付
│   ├── 已支付幂等返回
│   ├── 已取消订单抛异常
│   └── 已过期订单抛异常
├── OrderCancelService (3)
│   ├── 用户取消 — 退库存+退券
│   ├── ZSet 驱动超时自动取消
│   └── ZSet 为空时跳过
└── OrderQueryService (3)
    ├── 查询订单详情
    ├── 他人订单抛异常
    └── 分页查询
```

## 实现细节

**库存** — Redis Lua 原子扣减 + DB 乐观锁兜底。Lua 失败直接拒单，DB affected_rows==0 时回滚 Redis。

**幂等** — 下单传 `idempotencyKey`，Redis 存 24h，重复请求返回已有订单。支付对已付订单直接返回。

**优惠券** — 策略模式，满减券/折扣券（有最高优惠上限）/运费券。`OrderCreateService` 下单时调用 `CouponService.calculateDiscount()` 算折扣。

**超时取消** — Kafka Consumer 把待支付订单写入 Redis ZSet（score=过期时间戳），定时任务 `ZRANGEBYSCORE` 查过期订单而非扫 MySQL 全表。取消后发 CANCELLED 事件到 Kafka。

**追踪** — `TraceIdFilter` 生成 8 位短 ID 放 MDC + 响应头，日志里 `[traceId]` 串联请求。

**事件日志** — `[ORDER_EVENT] type=created/paid/cancelled orderNo=...`，grep 一条订单完整生命周期。

**健康检查** — `/actuator/health`，prod 仅暴露 health 端点。

## 有意的取舍

- 不用 service 接口 — 每个 service 就一个实现，等多实现场景了再提
- 订单服务拆成 4 个 — `OrderCreateService` / `OrderPayService` / `OrderCancelService` / `OrderQueryService`，不再一个 God Service 扛所有事
- 不用 Lombok — 减少编译期依赖，项目更轻量，IDEA 开箱即跑
- 商品列表不走缓存 — 组合条件太多命中率低，详情有缓存，列表等上 ES
- 雪花 ID workerId 自动检测网卡 — 容器化部署需注意冲突
- 商品图用 emoji+渐变色 — 零外部依赖，不会出现"苹果配风景照"

## 模拟的

- 短信 → 日志输出，控制台看
- 支付 → 接口直标已支付，没接微信/支付宝
- 运费 → 写死金额，没接物流

## 项目结构

```
src/main/java/com/likecommunity/
├── LikeCommunityApplication.java
├── common/
│   ├── enums/ResultCode.java
│   ├── result/Result.java
│   ├── exception/BizException.java
│   ├── exception/GlobalExceptionHandler.java
│   ├── utils/JwtUtil.java
│   └── web/TraceIdFilter.java
├── config/
│   ├── WebConfig.java
│   ├── RedisConfig.java
│   ├── MyBatisPlusConfig.java
│   ├── Knife4jConfig.java
│   ├── SecurityConfig.java
│   ├── DataInitializer.java
│   └── MyMetaObjectHandler.java
├── security/
│   ├── JwtInterceptor.java
│   └── LoginUserContext.java
├── entity/     12个实体 (含 sys_role/sys_menu/sys_user_role/seckill_activity)
├── mapper/     11个Mapper
├── dto/        6个DTO
├── service/
│   ├── UserService.java
│   ├── ProductService.java
│   ├── OrderCreateService.java     下单 + 幂等 + 优惠券核销
│   ├── OrderPayService.java        支付 + 幂等
│   ├── OrderCancelService.java     取消 + 超时自动取消(Redis ZSet)
│   ├── OrderQueryService.java      订单查询(纯读)
│   ├── CouponService.java
│   └── coupon/                    策略模式
│       ├── CouponStrategy.java
│       ├── FullReductionStrategy.java
│       ├── DiscountStrategy.java
│       └── FreeShippingStrategy.java
└── controller/
    ├── UserController.java
    ├── ProductController.java
    ├── OrderController.java
    ├── CouponController.java
    ├── AdminController.java       @CheckPermission RBAC
    ├── SeckillController.java     秒杀
    └── SearchController.java      ES/MySQL搜索
src/main/java/com/likecommunity/event/
    ├── OrderEvent.java              事件体
    ├── OrderEventProducer.java      Kafka 生产者
    └── OrderEventConsumer.java      Kafka 消费者
src/main/java/com/likecommunity/config/
    └── KafkaTopicConfig.java        topic 自动创建

src/main/resources/
├── application.yml              共享配置
├── application-dev.yml          本地
├── application-prod.yml         生产
├── logback-spring.xml
└── static/
    └── index.html               Vue3 H5

src/test/                         OrderServiceTest (14用例)

docker-compose.yml                MySQL + Redis + Kafka 一键启动
docker-compose.es.yml             ElasticSearch (可选扩展)
```
