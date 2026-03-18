# DianPing Demo 演示路径

这份文档只服务一个目标：

**让你在 5 到 10 分钟内，稳定把 `DianPing` 演示清楚。**

## 一、演示前准备

### 1. 环境

- MySQL：`localhost:3406`
- Redis：`localhost:16379`
- RabbitMQ：`localhost:5672`
- Elasticsearch：`localhost:19200`
- Spring Boot：建议固定 `localhost:8083`

### 2. 演示原则

不要把所有接口都扫一遍，固定按下面顺序：

```text
登录
 -> 商铺缓存治理
 -> 秒杀券创建与抢购
 -> MQ / 幂等 / 死信讲解
 -> 关注与 Blog 发布
 -> Feed 时间线
 -> ES 商铺搜索
```

---

## 二、5 分钟最小演示版本

### 第 1 步：登录

接口：

- `POST /auth/code`
- `POST /auth/login`
- `GET /auth/me`

你要讲的点：

- 不是匿名系统，所有写操作都有用户边界
- JWT 做认证，Redis 存验证码 / 会话数据

### 第 2 步：商铺缓存治理

接口：

- `POST /shop`
- `GET /shop/{id}?strategy=pass`
- `GET /shop/{id}?strategy=mutex`
- `GET /shop/{id}?strategy=logical`
- `POST /shop/{id}/preheat`
- `PUT /shop/{id}`

你要讲的点：

- `pass`：空值缓存，解决穿透
- `mutex`：互斥锁重建，解决击穿
- `logical`：热点商铺逻辑过期 + 后台异步重建
- 写后失效 / 重建，避免更新后缓存脏数据

### 第 3 步：秒杀券链路

接口：

- `POST /voucher/seckill`
- `POST /voucher/seckill/{voucherId}/stock/init`
- `POST /voucher/seckill/{voucherId}`

你要讲的点：

- 入口先走 Lua，原子判断库存和一人一单
- 不是同步下单，而是 MQ 异步削峰
- 订单消费端做 Redis 幂等和 DB 唯一键兜底

### 第 4 步：关注与 Feed

接口：

- `POST /follow/{followUserId}`
- `DELETE /follow/{followUserId}`
- `POST /blog`
- `GET /feed?maxTime=...&offset=...`

你要讲的点：

- 发布 Blog 时把 blogId 推给粉丝 ZSet
- 拉取时间线不是普通分页，而是 `score + offset`
- 这样能避免相同时间戳下的重复和漏数据

### 第 5 步：ES 搜索增强

接口：

- `POST /shop/reindex`
- `GET /shop/search?keyword=...`

你要讲的点：

- 商铺写入时同步 ES
- 搜索优先走 ES
- ES 不可用时可以降级到 DB 模糊查询

---

## 三、10 分钟增强版

如果你有 10 分钟，可以按这个节奏讲：

1. 登录与认证边界
2. 商铺缓存三套策略对比
3. 秒杀链完整解释
4. MQ、幂等、唯一键、死信补偿
5. Feed 时间线模型
6. ES 搜索增强
7. 和 `AISmartQA` 的差异化定位

---

## 四、最推荐的演示顺序

### 顺序 A：偏 Redis / 高并发

```text
登录
 -> 创建商铺
 -> 演示 pass / mutex / logical 三种缓存策略
 -> 创建秒杀券
 -> 抢券
 -> 讲 Lua / MQ / 幂等 / 死信
```

### 顺序 B：偏“系统感”

```text
登录
 -> 商铺缓存
 -> 秒杀链
 -> Follow + Blog + Feed
 -> ES 搜索
```

---

## 五、你现场必须强调的亮点

### 1. 商铺缓存不是只有一个 Redis get/set

而是：

- 穿透
- 击穿
- 雪崩
- 热点预热
- 写后失效

一整套治理。

### 2. 秒杀链不是“数据库扣库存”

而是：

```text
Lua 原子校验
 -> MQ 异步下单
 -> Redis 幂等
 -> DB 唯一键兜底
 -> 死信补偿
```

### 3. Feed 不是 pageNum/pageSize

而是：

```text
ZSet 时间线
 + maxTime
 + offset
```

这个点很适合大厂面试深挖。

---

## 六、演示时最容易踩的坑

### 1. 忘记先登录

写接口：

- `/shop`
- `/voucher/**`
- `/follow/**`
- `/blog`

都要 token。

### 2. 忘记初始化秒杀库存

创建秒杀券后，最好先打：

- `POST /voucher/seckill/{voucherId}/stock/init`

确保 Redis 库存已准备好。

### 3. Feed 第二页参数传错

第二次拉 Feed 时，要把上一次返回的：

- `nextMinTime`
- `nextOffset`

原样带回去。

### 4. ES 没启动

如果本机 `19200` 没起 ES，商铺搜索会自动降级到 DB，但你演示时要讲清楚：

- 现在优先走 ES
- 降级只是兜底

---

## 七、一句话总述

`DianPing` 这套 Demo 最好的讲法不是“我做了多少接口”，而是：

**我把商铺缓存治理、秒杀高并发链、Feed 时间线和 ES 搜索，做成了一个可深挖的高并发 Redis 工程项目。**