# 黑马点评「增强版」实现路径（AISmartQA 同款环境｜超详细可照做）

> 目标：把“黑马点评”从**功能跑通**升级为**大厂后端面试可深挖**的工程化版本，并且开发环境与 AISmartQA 对齐：
>
> - **Java 25**
> - **Spring Boot 3.5.11**（Web / Data JPA / Security / Validation）
> - **JJWT**（JWT 登录）
> - **MySQL / Redis / RabbitMQ / Elasticsearch**（Milvus 可选，不强制用）
>
> 你照着本文一步步做，最终会得到一个能在简历里写得“很丰满”的项目：
>
> **增强点（建议你简历里加粗、面试重点讲）：**
> 1. **缓存治理闭环**：穿透/击穿/雪崩（空值缓存、逻辑过期、互斥锁重建、TTL 随机化、热点 Key 预热）
> 2. **秒杀原子校验 + 扣减**：Redis **Lua** 原子脚本
> 3. **异步下单削峰**：**RabbitMQ**（生产者确认 + 消费端幂等 + 失败重试/死信）
> 4. **幂等闭环**：业务幂等（Redis/DB）+ **DB 唯一约束兜底**
> 5. **关注/Feed 时间线**：Redis **ZSet** 滚动分页（score+offset）
> 6. **锁粒度与场景化**：只在“热点重建、竞态写”使用**分布式锁**
>
---

## 0. 你要先准备什么

### 0.1 运行环境（与 AISmartQA 对齐）

- JDK：**25**（建议用 Temurin/OpenJDK 25）
- Spring Boot：**3.5.11**
- Maven：3.9+
- Docker / Docker Compose

> 提醒：Java 25 属于较新版本，如果你本机还没装，先把 **JAVA_HOME** 指向 JDK 25。

### 0.2 一键启动中间件（docker-compose）

把下面文件保存为 `docker-compose.yml`（你可以直接复制 AISmartQA 的 compose，然后把服务名保持一致）。

```yaml
services:
  mysql:
    image: mysql:8.0
    container_name: hm-mysql
    environment:
      MYSQL_ROOT_PASSWORD: root
      MYSQL_DATABASE: hm_dianping
      TZ: Asia/Shanghai
    ports:
      - "3306:3306"
    command: ["--default-authentication-plugin=mysql_native_password", "--character-set-server=utf8mb4", "--collation-server=utf8mb4_unicode_ci"]
    volumes:
      - ./data/mysql:/var/lib/mysql

  redis:
    image: redis:7
    container_name: hm-redis
    ports:
      - "6379:6379"
    command: ["redis-server", "--appendonly", "yes"]
    volumes:
      - ./data/redis:/data

  rabbitmq:
    image: rabbitmq:3-management
    container_name: hm-rabbitmq
    ports:
      - "5672:5672"
      - "15672:15672"
    environment:
      RABBITMQ_DEFAULT_USER: admin
      RABBITMQ_DEFAULT_PASS: admin

  elasticsearch:
    image: docker.elastic.co/elasticsearch/elasticsearch:8.13.4
    container_name: hm-es
    environment:
      - discovery.type=single-node
      - xpack.security.enabled=false
      - ES_JAVA_OPTS=-Xms512m -Xmx512m
    ports:
      - "9200:9200"
    volumes:
      - ./data/es:/usr/share/elasticsearch/data

  # Milvus 可选：点评项目本身不需要向量库。你想“环境完全一致”也可以起，但不建议把它写进点评核心链路。
  # milvus:
  #   image: milvusdb/milvus:v2.4.8
  #   ...（与 AISmartQA 相同即可）
```

启动：

```bash
docker compose up -d
```

检查：

- MySQL：`localhost:3306`（root/root）
- Redis：`localhost:6379`
- RabbitMQ 管理台：`http://localhost:15672`（admin/admin）
- ES：`http://localhost:9200`

---

## 1. 项目初始化（Spring Boot 3.5.11 + JPA + Security + JWT）

### 1.1 Spring Initializr 依赖

创建项目（建议命名：`hm-dianping-enhanced`），勾选：

- Spring Web
- Spring Data JPA
- Spring Security
- Validation
- Spring Data Redis
- Spring AMQP（RabbitMQ）
- Lombok

### 1.2 pom.xml（核心依赖清单）

> 下面版本以 Spring Boot 3.5.11 为基准（你可按 AISmartQA 的父工程版本统一）。

```xml
<dependencies>
  <dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-web</artifactId>
  </dependency>
  <dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-validation</artifactId>
  </dependency>

  <dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-data-jpa</artifactId>
  </dependency>
  <dependency>
    <groupId>com.mysql</groupId>
    <artifactId>mysql-connector-j</artifactId>
  </dependency>

  <dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-data-redis</artifactId>
  </dependency>

  <dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-security</artifactId>
  </dependency>

  <dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-amqp</artifactId>
  </dependency>

  <!-- JWT：JJWT（你 AISmartQA 用的就保持一致） -->
  <dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-api</artifactId>
    <version>0.11.5</version>
  </dependency>
  <dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-impl</artifactId>
    <version>0.11.5</version>
    <scope>runtime</scope>
  </dependency>
  <dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-jackson</artifactId>
    <version>0.11.5</version>
    <scope>runtime</scope>
  </dependency>

  <dependency>
    <groupId>org.projectlombok</groupId>
    <artifactId>lombok</artifactId>
    <optional>true</optional>
  </dependency>

  <dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-test</artifactId>
    <scope>test</scope>
  </dependency>
</dependencies>
```

> 如果你 AISmartQA 用了 `maven-toolchains-plugin` 或 `java.version=25`，这里也建议同样配置。

---

## 2. application.yml（统一配置风格）

建议做 profile：`application.yml` + `application-dev.yml`。

### 2.1 application.yml

```yaml
server:
  port: 8081

spring:
  profiles:
    active: dev

  jackson:
    time-zone: Asia/Shanghai

jwt:
  secret: "CHANGE_ME_TO_A_LONG_RANDOM_SECRET"
  expire-seconds: 86400

hm:
  redis:
    key-prefix:
      login-token: "login:token:"
      login-code: "login:code:"
      shop-cache: "cache:shop:"
      shop-null: "cache:shop:null:"
      lock: "lock:"
      seckill-stock: "seckill:stock:"
      seckill-order: "seckill:order:"
      feed: "feed:"

  mq:
    exchange: "hm.order.exchange"
    queue: "hm.order.queue"
    routing-key: "hm.order.create"
    dlx-exchange: "hm.order.dlx.exchange"
    dlx-queue: "hm.order.dlx.queue"
    dlx-routing-key: "hm.order.create.dlx"
```

### 2.2 application-dev.yml

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/hm_dianping?useSSL=false&characterEncoding=utf8&serverTimezone=Asia/Shanghai
    username: root
    password: root

  jpa:
    hibernate:
      ddl-auto: update
    properties:
      hibernate:
        format_sql: true
    open-in-view: false

  data:
    redis:
      host: localhost
      port: 6379

  rabbitmq:
    host: localhost
    port: 5672
    username: admin
    password: admin
    publisher-confirm-type: correlated
    publisher-returns: true
    template:
      mandatory: true
    listener:
      simple:
        acknowledge-mode: manual
        prefetch: 50
        retry:
          enabled: true
          initial-interval: 1000
          max-interval: 10000
          multiplier: 2
          max-attempts: 3

# Elasticsearch 先作为可选：需要时再接。
```

---

## 3. 数据库表（你先建好“能支撑增强点”的关键约束）

> 你可以直接使用黑马原始 SQL；这里我给的是“增强版必须要有”的表与索引。

### 3.1 用户表（tb_user）

字段建议：

- id BIGINT PK
- phone VARCHAR(20) UNIQUE
- nick_name VARCHAR(64)
- create_time / update_time

### 3.2 商铺表（tb_shop）

- id BIGINT PK
- type_id BIGINT
- name VARCHAR(128)
- address VARCHAR(256)

### 3.3 秒杀券与订单表（增强重点：唯一约束）

`tb_seckill_voucher`（秒杀券库存/时间窗）：

- voucher_id BIGINT PK
- stock INT
- begin_time DATETIME
- end_time DATETIME

`tb_voucher_order`（订单表）：

- id BIGINT PK
- user_id BIGINT
- voucher_id BIGINT
- status TINYINT
- create_time

**必须加唯一约束（兜底“一人一单”）：**

```sql
ALTER TABLE tb_voucher_order
  ADD UNIQUE KEY uk_user_voucher (user_id, voucher_id);
```

### 3.4 关注与 Feed

`tb_follow`：

- id
- user_id
- follow_user_id

`tb_blog`：

- id
- user_id
- content
- create_time

---

## 4. 工程骨架（建议目录结构）

```
com.example.hmdp
  ├─ config
  │   ├─ SecurityConfig.java
  │   ├─ RedisConfig.java
  │   ├─ RabbitMqConfig.java
  │   └─ WebMvcConfig.java
  ├─ common
  │   ├─ api
  │   │   ├─ ApiResponse.java
  │   │   └─ BizException.java
  │   ├─ constants
  │   │   ├─ RedisKeys.java
  │   │   └─ ErrorCode.java
  │   └─ util
  │       ├─ JwtUtil.java
  │       ├─ IdGenerator.java
  │       └─ JsonUtil.java
  ├─ domain
  │   ├─ entity
  │   ├─ dto
  │   └─ vo
  ├─ repository
  ├─ service
  ├─ controller
  └─ mq
      ├─ message
      ├─ producer
      └─ consumer
```

> 你基础一般时，最怕“到处散、写着写着找不到”。目录先搭好，后面照着填。

---

## 5. 统一返回体 + 全局异常（先把体验做对）

### 5.1 ApiResponse

```java
@Data
@AllArgsConstructor
@NoArgsConstructor
public class ApiResponse<T> {
  private int code;
  private String message;
  private T data;

  public static <T> ApiResponse<T> ok(T data){
    return new ApiResponse<>(0, "OK", data);
  }

  public static <T> ApiResponse<T> fail(int code, String msg){
    return new ApiResponse<>(code, msg, null);
  }
}
```

### 5.2 全局异常处理

- Validation 异常 -> 返回参数错误
- BizException -> 返回业务错误
- 其它异常 -> 500

---

## 6. 登录与鉴权（JWT + Redis 会话）

> 黑马原版是“token 存 Redis”，我们继续用，但技术栈按 AISmartQA：**Spring Security + JWT**。

### 6.1 登录流程（短信验证码）

**流程：**

1) `/auth/code`：生成 6 位验证码 -> Redis（TTL 2 分钟）
2) `/auth/login`：校验验证码 -> 创建用户（若不存在）-> 签发 JWT -> Redis 记录会话（TTL 1 天）

**Redis key：**

- `login:code:{phone}`
- `login:token:{token}`（value 存 userId、nickName 等）

### 6.2 JwtUtil（最小可用版）

```java
public class JwtUtil {
  public static String generateToken(Long userId, String secret, long expireSeconds) {
    Date now = new Date();
    Date exp = new Date(now.getTime() + expireSeconds * 1000);
    return Jwts.builder()
        .setSubject(String.valueOf(userId))
        .setIssuedAt(now)
        .setExpiration(exp)
        .signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)), SignatureAlgorithm.HS256)
        .compact();
  }

  public static Long parseUserId(String token, String secret) {
    Claims claims = Jwts.parserBuilder()
        .setSigningKey(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)))
        .build()
        .parseClaimsJws(token)
        .getBody();
    return Long.valueOf(claims.getSubject());
  }
}
```

### 6.3 Security（核心目标：让你“像大厂工程”）

- 除 `/auth/**` 外都需要登录
- Filter 从 Header `Authorization: Bearer xxx` 取 token
- 校验 token + 查 Redis 会话
- 设置 SecurityContext（后续直接拿 userId）

> 你不需要一口气写得特别复杂，先跑通“拿到 userId”。

---

## 7. 缓存治理（增强版最重要模块）

我们对“商铺查询”做缓存增强。这里你要做 3 套策略：

1) **缓存穿透**：空值缓存（+ 可选布隆过滤器）
2) **缓存击穿**：逻辑过期 或 互斥锁重建
3) **缓存雪崩**：TTL 随机化、热点预热、批量限速

### 7.1 统一缓存工具 CacheClient（强烈建议写）

为什么要写它？

- 你写 10 个接口都要缓存，不想复制粘贴
- 面试官问：“你们缓存逻辑怎么复用？”你可以拿这个讲

#### 7.1.1 缓存包装结构（逻辑过期）

```java
@Data
@AllArgsConstructor
@NoArgsConstructor
public class RedisData<T> {
  private LocalDateTime expireTime;
  private T data;
}
```

#### 7.1.2 CacheClient（核心方法）

你至少写 3 个方法：

- `queryWithPassThrough`：穿透（空值缓存）
- `queryWithMutex`：击穿（互斥锁）
- `queryWithLogicalExpire`：击穿（逻辑过期 + 异步重建）

伪代码（先理解流程）：

**queryWithPassThrough（空值缓存）**

1) 查 Redis
2) 命中：
   - 若是空值标记 -> 返回 null
   - 否则返回对象
3) 未命中：查 DB
4) DB 为空：写空值缓存（短 TTL）
5) DB 有值：写缓存（正常 TTL + 随机）

**queryWithMutex（互斥锁重建）**

1) Redis miss
2) 尝试拿锁 `lock:shop:{id}`
3) 拿到锁：查 DB -> 回填 -> 释放锁
4) 没拿到锁：sleep 50ms -> 重试读缓存

**queryWithLogicalExpire（逻辑过期）**

1) Redis 命中拿到 RedisData（含 expireTime）
2) 如果未过期：直接返回
3) 如果已过期：
   - 尝试拿锁
   - 拿到锁：异步线程重建缓存（立即返回旧值）
   - 没拿到锁：直接返回旧值

> 逻辑过期的本质：**不阻塞用户请求**，而是后台重建。

### 7.2 商铺查询接口（落地缓存治理）

- `GET /shop/{id}`
- Service 内调用 CacheClient

建议你最终用：

- 平常：`queryWithPassThrough`
- 热点 shop：`queryWithLogicalExpire`

**如何判断热点？**

- 你可以先手工配置：`HOT_SHOP_IDS=1,2,3`
- 或者用访问计数（Redis incr）超过阈值则走逻辑过期

### 7.3 验证方法（一定要做）

- 穿透：查一个不存在的 id，多次请求应该不会打 DB
- 击穿：并发请求同一 shopId：
  - 互斥锁：只有 1 个线程回源 DB
  - 逻辑过期：请求不阻塞，但后台会重建

---

## 8. 秒杀增强：Lua 原子校验 + RabbitMQ 异步下单

这是“增强版”的第二核心。

### 8.1 秒杀目标链路

**用户请求 -> Redis Lua 原子校验/扣减 -> 发送 MQ -> 返回成功（排队中） -> MQ 消费者落库订单**

这么做的意义：

- Redis 做原子校验（极快）
- MQ 削峰，MySQL 不会被打爆
- 消费端做幂等，保证最终一致

### 8.2 Redis Key 设计

- `seckill:stock:{voucherId}`：库存
- `seckill:order:{voucherId}`：Set，记录下过单的 userId（用于“一人一单”快速判断）

### 8.3 Lua 脚本（原子校验 + 扣减 + 标记下单）

新建 `src/main/resources/lua/seckill.lua`：

```lua
-- KEYS[1] = stockKey  seckill:stock:{voucherId}
-- KEYS[2] = orderKey  seckill:order:{voucherId}
-- ARGV[1] = userId

local stock = tonumber(redis.call('GET', KEYS[1]))
if stock == nil then
  return 3  -- 未初始化
end
if stock <= 0 then
  return 1  -- 库存不足
end

-- 一人一单
if redis.call('SISMEMBER', KEYS[2], ARGV[1]) == 1 then
  return 2  -- 重复下单
end

-- 扣库存
redis.call('DECR', KEYS[1])
-- 标记用户已下单
redis.call('SADD', KEYS[2], ARGV[1])

return 0
```

返回码约定：

- 0：成功（已扣库存 + 标记）
- 1：库存不足
- 2：重复下单
- 3：库存未初始化

### 8.4 秒杀接口（Controller/Service）

**接口：**`POST /voucher/seckill/{voucherId}`

**服务逻辑：**

1) 从 SecurityContext 拿到 userId
2) 执行 Lua
3) 若成功：发送 MQ（带 userId/voucherId/orderId）
4) 立即返回“下单请求已受理”

> 订单 id 建议在请求端先生成（雪花/时间戳），这样消息里就带 orderId，消费端更容易做幂等。

### 8.5 RabbitMQ 设计（可靠 + 可重试）

我们用：

- 业务交换机：`hm.order.exchange`
- 业务队列：`hm.order.queue`
- 死信交换机：`hm.order.dlx.exchange`
- 死信队列：`hm.order.dlx.queue`

#### 8.5.1 RabbitMqConfig（声明交换机/队列/绑定）

你可以用 Spring AMQP 的 `@Bean` 声明：

- direct exchange
- queue（设置 x-dead-letter-exchange / routing-key）

> 如果你基础一般：先照抄 AISmartQA 的 MQ 声明写法最稳。

### 8.6 消费者：落库订单（幂等 + 唯一约束兜底）

消费端必须做到：

- **重复消息**不会生成重复订单
- DB 插入失败（唯一键冲突）要当作“已下单”处理

建议做两层幂等：

1) **Redis 幂等**：`order:dedup:{orderId}` setnx（短 TTL）
2) **DB 唯一索引兜底**：`uk_user_voucher(user_id, voucher_id)`

消费步骤：

1) 解析消息：userId/voucherId/orderId
2) setnx(order:dedup:orderId) 成功才继续
3) DB 插入订单
   - 若唯一键冲突：说明已经有订单 -> ack
4) ack 消息

> 为什么要两层？
>
> - Redis 幂等：快，挡住大多数重复
> - DB 唯一键：最终兜底，防止任何边界问题

### 8.7 失败补偿（你至少要有“说得清楚”的方案）

- 消费失败：nack + requeue 或进入重试
- 多次失败：进入 DLQ（死信队列）
- 你提供一个“手动补偿接口”：
  - 从 DLQ 拉取消息或记录到表再补偿

> 简历里可以写：**消费端幂等 + 重试 + 死信 + 手动补偿**。

### 8.8 验证秒杀增强

1) 初始化库存：把某 voucherId 的库存写入 Redis：

```bash
redis-cli SET seckill:stock:1 100
```

2) 用压测工具（JMeter/ApacheBench/wrk）并发打接口
3) 观察：

- Redis 库存不会变成负数
- 同一用户不会下两单
- MySQL 最终订单数 <= 库存

---

## 9. Feed 流增强：ZSet 时间线（滚动分页）

这是第三个“面试很爱问”的点。

### 9.1 基本模型

- 关注关系：A 关注 B
- B 发 blog（探店）时，把 blogId 推给所有粉丝的收件箱：
  - `feed:{followerId}` -> ZSet
  - score = 发布时间戳

### 9.2 发布 blog（推送到粉丝 ZSet）

流程：

1) blog 落库（tb_blog）
2) 查 followers（tb_follow where follow_user_id = 当前用户）
3) 对每个 follower：
   - `ZADD feed:{followerId} {ts} {blogId}`

> 这一步如果粉丝很多，后期可以异步化（MQ/批处理），但你先做同步可跑通。

### 9.3 拉取 Feed（滚动分页：score + offset）

接口：`GET /feed?maxTime=xxx&offset=yyy`

思路：

- 用 `ZREVRANGEBYSCORE` 查 `score <= maxTime` 的数据
- 返回固定 size（如 10）
- 同时计算下一次的 `minTime` 与 `offset`

为什么要 offset？

- 因为同一毫秒可能有多条数据（score 相同）
- 仅用 maxTime 会“重复/漏掉”

返回：

- items
- nextMinTime
- nextOffset

> 这个点写在简历里很加分：**ZSet 滚动分页防重/防漏**。

---

## 10. Elasticsearch（可选增强：让项目更像真实业务）

点评系统很适合做“商铺搜索”。

你可以做一个最小可用闭环：

1) 启动 ES
2) 建 index：`shop`
3) 写一个同步脚本：把 MySQL 的 tb_shop 全量导入 ES
4) 实现接口：`GET /shop/search?keyword=xxx`

> 你基础一般的话：ES 不要一上来就做复杂分词/高亮/地理距离排序。先实现 keyword match 即可。

---

## 11. 你需要的“关键代码清单”（按模块列出来）

为了让你不迷路，我把你最终要写的文件列成 checklist：

### 11.1 登录

- `AuthController`：发验证码、登录
- `JwtAuthFilter`：解析 token、查 Redis 会话、写入 SecurityContext
- `SecurityConfig`：放行 /auth/**

### 11.2 缓存

- `CacheClient`（三种策略）
- `RedisData`（逻辑过期包装）
- `ShopService#getById` 调用 CacheClient

### 11.3 秒杀

- `seckill.lua`
- `VoucherSeckillService`：执行 Lua + 发 MQ
- `RabbitMqConfig`：exchange/queue/dlx
- `OrderCreateProducer`
- `OrderCreateConsumer`（幂等 + 落库 + ack/nack）
- `VoucherOrderRepository` + `unique(user_id, voucher_id)`

### 11.4 Feed

- `BlogService#publish`
- `FeedController#query`

---

## 12. 简历写法（后端版可直接用）

你把项目名写成：

**本地生活点评平台（高并发与缓存增强版）**

技术栈：Java 25、Spring Boot 3.5.11、Spring Security、Spring Data JPA、MySQL、Redis、RabbitMQ、Elasticsearch

- 构建商铺查询缓存体系，落地 **缓存穿透/击穿/雪崩治理**（空值缓存、互斥锁重建、逻辑过期+异步重建、TTL 随机化），提升热点读稳定性。
- 设计优惠券秒杀链路，采用 **Redis Lua 原子校验+扣减** + **RabbitMQ 异步下单削峰**，并通过 **幂等控制 + DB 唯一约束兜底** 保障并发一致性。
- 基于 **Redis ZSet** 实现关注/Feed 时间线，支持 score+offset 滚动分页，解决分页 **防重/防漏** 问题；（可选）接入 ES 实现商铺搜索。

**建议加粗（面试深挖点）：**

- **缓存击穿（逻辑过期/互斥锁）**
- **Redis Lua 原子扣减**
- **RabbitMQ 异步削峰（重试/死信）**
- **幂等 + DB 唯一键兜底**
- **ZSet 滚动分页（score+offset）**

---

## 13. 常见坑（你提前避坑）

1) **JWT secret 太短**：HS256 需要足够长（建议 32+ 字符）
2) **JPA open-in-view**：建议关掉（`open-in-view: false`）
3) **MQ ack 模式**：手动 ack，不要自动（不然失败会丢消息）
4) **Lua 脚本 key 传错**：要传 KEYS，不要把 key 拼到 ARGV
5) **秒杀库存初始化**：必须先把库存写 Redis，不然脚本返回 3
6) **ZSet 分页重复**：必须同时维护 offset

---

## 14. 你下一步怎么做（最省事路线）

如果你基础一般，建议按这个顺序实现（不要跳）：

1) docker-compose 起 MySQL/Redis/RabbitMQ
2) 登录（JWT + Redis 会话）跑通
3) 商铺查询缓存：先 PassThrough（空值缓存）
4) 缓存击穿：加互斥锁；再加逻辑过期
5) 秒杀：Lua 原子校验 + 扣减
6) RabbitMQ 异步下单：producer + consumer（幂等 + 唯一键兜底）
7) Feed：ZSet 推送 + 滚动分页
8) ES 搜索（可选）

---

## 15. 你把这些信息补给我，我可以把“关键代码”进一步写到可直接复制运行

为了让你写得更快，我需要你确认 3 个点（直接回一句话就行）：

1) 你 AISmartQA 的 JWT 是不是用 `Authorization: Bearer xxx`？
2) 你 AISmartQA RabbitMQ 的交换机/队列命名规范是什么（或你想用本文的命名）？
3) 你希望“秒杀下单”是：
   - A. 只写订单（不扣 MySQL 库存）
   - B. MySQL 也扣库存（更真实，但更复杂）


---

## 16. 配套材料索引

如果你现在要把这个项目当作大厂后端面试主项目来准备，建议直接结合下面几份材料一起使用：

- 项目总入口：[README.md](./README.md)
- 固定 Demo 路线：[docs/01-Demo演示路径.md](./docs/01-Demo演示路径.md)
- 高频问答清单：[docs/02-高频问答清单.md](./docs/02-高频问答清单.md)
- 简历与讲稿：[docs/03-简历项目描述与讲稿.md](./docs/03-简历项目描述与讲稿.md)
- 10分钟稳定讲稿与追问树：[docs/04-10分钟稳定讲稿与追问树.md](./docs/04-10分钟稳定讲稿与追问树.md)

这样你后面可以按：

```text
实现路径总文档
 -> 固定 Demo
 -> 高频深问
 -> 简历和讲稿
```

这套顺序来准备，而不是只停留在“代码实现”层面。