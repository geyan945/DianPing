# DianPing

`DianPing` 是一个面向大厂后端面试准备的高并发 Redis 工程项目，不是普通 CRUD 电商 Demo。

当前项目已经完成这些核心增强能力：

- JWT 登录与 Redis 验证码 / 会话
- 商铺缓存治理闭环
  - 缓存穿透：空值缓存
  - 缓存击穿：互斥锁重建
  - 热点商铺：逻辑过期 + 异步重建
  - 缓存雪崩：TTL 随机化
  - 热点预热与写后失效
- 秒杀券链路
  - Redis Lua 原子校验
  - RabbitMQ 异步下单削峰
  - Redis 幂等 + DB 唯一键兜底
  - 死信补偿回滚
- 关注 / Feed 流
  - ZSet 时间线推送
  - `score + offset` 滚动分页
- Elasticsearch 商铺搜索增强
  - 商铺索引同步
  - 搜索降级到数据库模糊查询

## 项目定位

这个项目的目标不是和 `AISmartQA` 重复，而是专门补你：

- Redis 深度使用
- 高并发工程能力
- MQ 削峰与幂等
- 缓存一致性与治理
- 时间线 / 热点数据模型

所以它更适合在简历里承担：

**高并发 Redis 工程主项目**

## 技术栈

- Java 25
- Spring Boot 3.5.11
- Spring Security / Spring Data JPA / Validation
- MySQL / Redis / RabbitMQ / Elasticsearch
- JWT / Lua

## 当前闭环

```text
登录
 -> 商铺查询与缓存治理
 -> 秒杀券 Lua 原子校验
 -> RabbitMQ 异步下单
 -> Redis 幂等 + DB 唯一键兜底
 -> 死信补偿
 -> 关注
 -> 发布 Blog
 -> Feed 时间线滚动分页
 -> ES 商铺搜索增强
```

## 当前环境

- MySQL：`localhost:3406`
- Redis：`localhost:16379`
- RabbitMQ：`localhost:5672`
- Elasticsearch：`localhost:19200`
- Spring Boot：默认 `localhost:8083`

## 推荐阅读顺序

- 实现路径总文档：[黑马点评增强版_实现路径（AISmartQA同款环境_超详细）](./黑马点评增强版_实现路径（AISmartQA同款环境_超详细）.md)
- 固定 Demo 路线：[docs/01-Demo演示路径.md](./docs/01-Demo演示路径.md)
- 高频面试问答：[docs/02-高频问答清单.md](./docs/02-高频问答清单.md)
- 简历与讲稿：[docs/03-简历项目描述与讲稿.md](./docs/03-简历项目描述与讲稿.md)
- 10分钟稳定讲稿与追问树：[docs/04-10分钟稳定讲稿与追问树.md](./docs/04-10分钟稳定讲稿与追问树.md)

## 当前阶段建议

`DianPing` 现在已经具备主项目级别，不建议继续无限扩功能。

下一步应聚焦：

- 固定 Demo 路径
- 高频问答准备
- 简历项目描述打磨
- 和 `AISmartQA`、`AgentOps` 做定位区分