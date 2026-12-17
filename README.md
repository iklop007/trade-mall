# 淘商城 · 电商交易系统（Spring Cloud Alibaba 微服务 + DDD + Vue3 全栈项目）

覆盖交易域核心链路的电商系统：
购物车、订单、库存、营销优惠、支付、履约、售后退款、对账、秒杀、稳定性保障。

> 技术栈：Java 17 · Spring Boot 3.2.5 · Spring Cloud Alibaba（Nacos，Spring Cloud 2023.0.3）· Dubbo 3.3.6（Triple）·
> Seata 2.6（TCC+AT）· RocketMQ 5 · MyBatis-Plus · MySQL 8 · Redis · Vue 3 · Element Plus · Vite
>
> 架构形态：**7 个微服务 + 网关**，DDD 四层，每服务独立数据库，前端零改动经网关透明代理。
> 改造设计与决策见 `docs/08-微服务架构改造.md`。

---

## 一、快速启动（微服务模式）

### 前置条件
- JDK 17+、Maven 3.8+、MySQL 8（本机 root/root，端口 3306）、Redis（端口 6379）
- 中间件：Nacos / Seata Server / RocketMQ（无 docker 环境用脚本自动下载二进制到 `deploy/runtime/`；有 docker 环境用 `deploy/docker-compose.yml`）

### 1. 建库（一次性）
```bash
mysql -uroot -proot < deploy/mysql/init/00_databases.sql   # 7 个业务库 + seata 库
mysql -uroot -proot < deploy/mysql/init/10_seata.sql       # Seata Server 全局/分支/锁表
```

### 2. 启动中间件
```bash
./deploy/download-runtime.sh       # 首次使用：下载 Nacos/Seata/RocketMQ 二进制到 deploy/runtime/（start-local.sh 缺失时也会自动触发）
./deploy/start-local.sh            # 无 docker：Nacos(8848) + Seata(8091) + RocketMQ(9876/10911)
# 或有 docker：
cd deploy && docker compose up -d  # mysql 多库 + redis + nacos + seata + rocketmq + dashboard
```

### 3. 构建并启动 8 个服务（按依赖顺序 + 健康检查）
```bash
./deploy/start-services.sh         # mvn package -DskipTests + 逐个启动 tm-user→product→inventory→cart→marketing→trade→payment→gateway
# 日志: deploy/runtime/service-logs/；停止: ./deploy/start-services.sh stop
```

### 4. 前端（零改动）
```bash
cd frontend && npm install && npm run dev    # http://localhost:5173，API 代理到 8080 网关
```

### 一键压测（防超卖验证，打网关）
```bash
python3 scripts/load_test.py --activity 1 --users 200 --concurrency 50
```

### 单元测试
```bash
mvn test    # 订单状态机 / 熔断器（tm-common、tm-trade）
```

---

## 二、系统架构

```mermaid
graph TB
    subgraph 前端
        UI[Vue3 + Element Plus 淘商城]
    end
    subgraph 接入层
        GW[tm-gateway 8080<br/>Spring Cloud Gateway<br/>/api/** 路由 + traceId]
    end
    subgraph 微服务（DDD 四层，每服务独立库）
        USER[tm-user<br/>用户]
        PROD[tm-product<br/>商品目录]
        INV[tm-inventory<br/>库存 TCC 资源<br/>Redis Lua + DB 条件更新 + 预占台账]
        CART[tm-cart<br/>购物车]
        MKT[tm-marketing<br/>券 TCC + 秒杀限流/扣减]
        TRADE[tm-trade<br/>订单+履约+售后<br/>G1/G3/G4 全局事务 TM]
        PAY[tm-payment<br/>支付+对账<br/>G2/G2b 全局事务 TM]
    end
    subgraph 基础设施
        NACOS[Nacos 注册中心]
        SEATA[Seata Server<br/>TCC 协调 + AT undo]
        MQ[RocketMQ 5<br/>PAY_SUCCESS / ORDER_CLOSED / SECKILL_ORDER_CREATE]
        DB[(MySQL 8<br/>7 库：唯一索引 + 条件更新 + undo_log + tcc_fence_log + shedlock)]
        REDIS[(Redis<br/>Lua 原子脚本：库存/秒杀/限流)]
    end

    UI --> GW
    GW --> USER & PROD & INV & CART & MKT & TRADE & PAY
    TRADE -.Dubbo/TCC.-> INV & MKT & CART & PROD
    PAY -.Dubbo/TCC.-> TRADE & INV & MKT
    MKT --outbox--> MQ
    TRADE --outbox--> MQ
    PAY --outbox--> MQ
    MQ --> TRADE & INV & MKT
    TRADE & PAY -.@GlobalTransactional.-> SEATA
    INV & MKT & TRADE & PAY --> DB
    INV & MKT & TRADE --> REDIS
    TRADE & PAY & MKT & INV --> NACOS
```

**核心设计决策**（详见 `docs/`）：

| 问题 | 方案 | 文档 |
|---|---|---|
| 服务拆分与 DDD | 7 服务限界上下文 + 四层架构 + tm-api Dubbo 契约 | `docs/08-微服务架构改造.md` |
| 分布式事务 | Seata **TCC**（库存/券/支付资源）+ 本地 AT 混用；G1 下单 / G2 支付回调 / G2b 关单自动退款 / G3 退款 / G4 秒杀建单 五个全局事务 | `docs/08` + `docs/04-分布式事务与最终一致性.md` |
| 跨全局事务衔接 | t_stock_reservation 预占台账状态机（RESERVED→CONFIRMED→RESTOCKED/CANCELLED/RELEASED） | `docs/08` |
| 库存防超卖 | Redis Lua 预扣（快路径） + DB 条件更新（兜底） + 台账 + 流水 + 对账回收 | `docs/03-库存防超卖方案.md` |
| 事件驱动 | 本地消息表 outbox → RocketMQ 投递（租约抢占 + 指数退避 + 死信重投），消费端幂等 | `docs/04` |
| 幂等/防重 | Redis token（一次性） + 幂等表唯一索引 + 回调去重表 + 状态机条件更新 + TCC fence | `docs/05-幂等防重设计.md` |
| 订单状态流转 | 显式状态机（合法流转表）+ 条件更新 + 状态流水（事件溯源） | `docs/02-订单状态机设计.md` |
| 资损防控 | 回调金额校验拒付 + 支付成功但订单已关闭自动退款（G2b） + T+1 对账 | `docs/06-对账与资损防控.md` |
| 大促保障 | 滑动窗口限流 + 熔断降级 + 混沌演练 + 全链路压测 + ShedLock 定时任务互斥 | `docs/07-大促稳定性保障.md` |

---

## 三、功能路径（10 分钟走完交易全链路）

1. **逛 & 加购**：首页商品/搜索 → 商品详情 → 加入购物车
2. **领券**：领券中心领「满299减50」→ 我的优惠券
3. **下单**：购物车勾选 → 结算页（收货信息 + 选券）→ 提交订单（防重 token + 幂等 + 限流 + G1 全局事务）
4. **支付**：收银台 → 模拟支付（1 秒后渠道异步回调）→ G2 全局事务（回调幂等 + 金额校验 + 库存确认 + 券核销）
5. **履约**：PAY_SUCCESS 消息 → 自动发货（顺丰/京东物流）→ 60 秒后签收
6. **售后**：订单详情申请退款 → 订单置为退款中 → 自动审核 → G3 全局事务原路退款 → 库存回补
7. **秒杀**：秒杀频道抢购 → 限流 + Redis 原子扣减 + 一人一单 → SECKILL_ORDER_CREATE 消息 → G4 异步建单
8. **对账**：运营后台 → 对账中心 → 触发对账 → 差异列表处理
9. **故障演练**：运营后台 → 稳定性演练 → 注入营销故障/金额篡改/全局事务回滚开关

### 混沌演练脚本（经网关）
```bash
# 营销故障 -> 熔断降级（下单仍成功，自动无优惠）
curl -X POST localhost:8080/api/admin/chaos/coupon -H 'Content-Type: application/json' -d '{"fail":true}'

# 金额篡改 -> 回调被拒付（支付单保持待支付，日志输出【资损告警】）
curl -X POST localhost:8080/api/admin/chaos/payment -H 'Content-Type: application/json' -d '{"tamper":true}'

# G1 下单全局事务回滚演练（库存预扣后注入失败，观察 TCC cancel + 台账 + fence）
curl -X POST localhost:8080/api/admin/chaos/trade -H 'Content-Type: application/json' -d '{"createFailAfterReserve":true}'

# G2 支付回调全局事务回滚演练（确认/核销后注入失败）
curl -X POST localhost:8080/api/admin/chaos/payment -H 'Content-Type: application/json' -d '{"callbackFailAfterConfirm":true}'

# 全部恢复
curl -X POST localhost:8080/api/admin/chaos/reset
```

---

## 四、目录结构

```
trade-mall/
├── pom.xml                        # Maven parent（12 个模块）
├── tm-common/                     # 统一响应/异常/常量/熔断器/消息信封
├── tm-common-web/                 # traceId/用户上下文/异常处理/MyBatis/ShedLock/限流 自动装配
├── tm-common-mq/                  # outbox 本地消息表 + RocketMQ 投递/消费支持
├── tm-api/                        # Dubbo 契约：RPC 接口 + TCC 接口 + DTO
├── tm-gateway/                    # Spring Cloud Gateway（8080，WebFlux）
├── tm-user/ tm-product/ tm-inventory/ tm-cart/
├── tm-marketing/ tm-trade/ tm-payment/
│   └── src/main/java/com/trademall/<域>/
│       ├── interfaces/            # REST Controller / Dubbo 提供者 / TCC 提供者 / 组装器
│       ├── application/           # AppService 编排 / tx 全局事务(TM) / local 本地事务(AT) / event 消费者
│       ├── domain/                # 聚合根 / 状态机 / 领域服务（务实 DDD：实体即持久化实体）
│       └── infrastructure/        # Mapper / 仓储实现 / Redis+Lua / 防腐层(RPC) / Job / 混沌开关
├── frontend/                      # Vue3 前端（零改动）
├── scripts/load_test.py           # 秒杀压测脚本（打网关，防超卖验证）
├── deploy/
│   ├── docker-compose.yml         # 有 docker 环境：mysql(8库)/redis/nacos/seata/rocketmq/dashboard
│   ├── download-runtime.sh        # 下载中间件二进制到 deploy/runtime/（官方源 + Seata 安全补丁 jar）
│   ├── start-local.sh             # 无 docker：自动下载二进制 + 启动 Nacos/Seata/RocketMQ
│   ├── start-services.sh          # 一键构建 + 按依赖顺序启动 8 个服务（健康检查）
│   ├── mysql/init/                # 00 建库 / 10 Seata Server 表
│   ├── seata/resources/           # Seata Server 配置（docker 版 + 本地版）
│   └── rocketmq/                  # broker 配置（docker 版 + 本地版）
└── docs/                          # 01~07 设计文档 + 08 微服务架构改造
```

---

## 五、Seata 回滚验证速查（数据库观测点）

| 全局事务 | 注入开关 | 期望结果 |
|---|---|---|
| G1 下单 | `/api/admin/chaos/trade {createFailAfterReserve:true}` | 下单失败；t_stock_reservation 该单 1→4；t_stock/Redis 复原；tcc_fence_log=ROLLBACKED；无 t_order；券仍 UNUSED |
| G2 支付回调 | `/api/admin/chaos/payment {callbackFailAfterConfirm:true}` 后重放 mock/notify | 回调 fail；t_payment 回 1；回调日志被 undo；订单仍 10；台账 2→1；券 3→2；恢复开关后重放成功 |
| G2b 关单自动退款 | 下单→收银台→不支付→取消订单→手工 mock/notify | 回调 success；订单保持 60；t_payment=4(refund_no)；t_refund 成功态自动退款单 |
| G3 退款 | `/api/admin/chaos/payment {refundFail:true}` | approve 失败；退款单回 1；订单回 70；台账保持 2；支付单保持 2；关开关后自动审核下轮成功 |

全程观测：`t_stock_reservation` / `tcc_fence_log` / `undo_log` / `t_stock` / Redis hash / `t_user_coupon` 六处一致；
Seata 库 `global_table/branch_table` 事务结束后清空。
