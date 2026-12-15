# 淘商城 · 电商交易系统（Spring Boot + Vue3 全栈项目）

覆盖交易域核心链路的电商系统：
购物车、订单、库存、营销优惠、支付、履约、售后退款、对账、秒杀、稳定性保障。

> 技术栈：Java 17 · Spring Boot 3.2 · MyBatis-Plus · MySQL 8 · Redis 8 · Vue 3 · Element Plus · Vite

---

## 一、快速启动

### 前置条件
- JDK 17+、Maven 3.8+、MySQL 8（本机 root/root，端口 3306）、Redis（端口 6379）
- 数据库/表结构/种子数据**全自动**：首次启动自动建库表 + 灌入 12 个商品、4 张优惠券、2 场秒杀活动

### 启动（单进程：后端 + 前端一体化）
```bash
cd trade-mall
mvn spring-boot:run
# 打开浏览器访问 http://localhost:8080
```

### 前端独立开发模式（可选）
```bash
cd trade-mall/frontend
npm install && npm run dev     # http://localhost:5173，API 自动代理到 8080
npm run build                  # 产物拷贝到 src/main/resources/static 后由 Spring Boot 托管
```

### 一键压测（防超卖验证）
```bash
python3 scripts/load_test.py --activity 1 --users 200 --concurrency 50
```

### 单元测试
```bash
mvn test    # 订单状态机 / 熔断器
```

---

## 二、系统架构

```mermaid
graph TB
    subgraph 前端
        UI[Vue3 + Element Plus 淘商城]
    end
    subgraph 交易系统（模块化单体，领域边界预留微服务拆分）
        GW[API 层：统一响应 / traceId / 限流注解 / 幂等]
        ORDER[订单域<br/>状态机 / 防重 / 幂等]
        STOCK[库存域<br/>Redis Lua 预扣 + DB 条件更新]
        COUPON[营销域<br/>领券 / 锁定 / 核销]
        PAY[支付域<br/>回调幂等 / 金额校验]
        FULFILL[履约域<br/>发货 / 签收模拟]
        REFUND[售后域<br/>退款 / 库存回补]
        SECKILL[秒杀域<br/>Redis 预扣 + 防重 + 异步下单]
        RECON[对账域<br/>平台流水 vs 渠道账单]
    end
    subgraph 基础设施
        DB[(MySQL 8<br/>唯一索引兜底幂等)]
        REDIS[(Redis 8<br/>Lua 原子脚本)]
    end
    subgraph 异步与稳定性
        OUTBOX[本地消息表<br/>Transactional Outbox]
        JOB[定时任务<br/>关单 / 对账 / 库存兜底]
        CB[限流 + 熔断降级 + 混沌演练]
    end

    UI --> GW
    GW --> ORDER & COUPON & PAY & SECKILL & RECON & FULFILL & REFUND
    ORDER --> STOCK & COUPON & OUTBOX
    PAY --> ORDER & OUTBOX
    SECKILL --> OUTBOX
    OUTBOX --> FULFILL & STOCK & SECKILL
    ORDER & STOCK & COUPON & PAY --> DB
    STOCK & SECKILL & CB --> REDIS
    JOB --> ORDER & RECON & STOCK
    CB --> ORDER & COUPON & PAY
```

**核心设计决策**（详见 `docs/`）：

| 问题 | 方案 | 文档 |
|---|---|---|
| 库存防超卖 | Redis Lua 预扣（快路径） + DB 条件更新（兜底） + 库存流水 + 对账回收 | `docs/03-库存防超卖方案.md` |
| 分布式事务/最终一致性 | 本地消息表 Transactional Outbox：业务与消息同事务，轮询派发 + 指数退避 + 死信 | `docs/04-分布式事务与最终一致性.md` |
| 幂等/防重 | Redis token（一次性） + 幂等表唯一索引 + 回调去重表 + 状态机条件更新 | `docs/05-幂等防重设计.md` |
| 订单状态流转 | 显式状态机（合法流转表）+ 条件更新 + 状态流水（事件溯源） | `docs/02-订单状态机设计.md` |
| 资损防控 | 回调金额校验拒付 + 支付成功但订单已关闭自动退款 + T+1 对账 | `docs/06-对账与资损防控.md` |
| 大促保障 | 滑动窗口限流 + 熔断降级 + 混沌演练 + 全链路压测 | `docs/07-大促稳定性保障.md` |

---

## 三、功能路径（10 分钟走完交易全链路）

1. **逛 & 加购**：首页商品/搜索 → 商品详情 → 加入购物车
2. **领券**：领券中心领「满299减50」→ 我的优惠券
3. **下单**：购物车勾选 → 结算页（收货信息 + 选券）→ 提交订单（防重 token + 幂等 + 限流）
4. **支付**：收银台 → 模拟支付（1 秒后渠道异步回调）→ 回调幂等 + 金额校验入账
5. **履约**：消息表异步通知 → 自动发货（顺丰/京东物流）→ 60 秒后签收
6. **售后**：订单详情申请退款 → 订单置为退款中 → 自动审核 → 原路退款 → 库存回补（订单时间线完整可审计）
7. **秒杀**：秒杀频道抢购 → Redis 原子扣减 → 一人一单 → 异步生成订单
8. **对账**：运营后台 → 对账中心 → 触发对账 → 差异列表处理
9. **故障演练**：运营后台 → 稳定性演练 → 注入营销故障/金额篡改，观察熔断降级与资损拒付

### 混沌演练脚本
```bash
# 营销故障 -> 熔断降级（下单仍成功，自动无优惠）
curl -X POST localhost:8080/api/admin/chaos/coupon -H 'Content-Type: application/json' -d '{"fail":true}'

# 金额篡改 -> 回调被拒付（支付单保持待支付，日志输出【资损告警】）
curl -X POST localhost:8080/api/admin/chaos/payment -H 'Content-Type: application/json' -d '{"tamper":true}'

# 全部恢复
curl -X POST localhost:8080/api/admin/chaos/reset
```

---

## 四、目录结构

```
trade-mall/
├── pom.xml                      # Spring Boot 3.2 工程
├── README.md
├── scripts/load_test.py         # 秒杀压测脚本（防超卖验证）
├── frontend/                    # Vue3 前端（构建产物已托管到后端 static）
└── src/main/
    ├── resources/
    │   ├── application.yml      # 交易域业务参数
    │   ├── sql/schema.sql       # 建表脚本（20 张表，含唯一索引/注释）
    │   ├── sql/data.sql         # 种子数据（幂等）
    │   ├── lua/                 # Redis Lua 原子脚本（防超卖/秒杀/限流）
    │   └── static/              # 前端构建产物
    └── java/com/trademall/
        ├── common/              # 统一响应 / traceId / 用户上下文 / 幂等表
        ├── config/              # Redis Lua 注册 / Web / MyBatis / 定时任务池
        ├── product/             # 商品 / 库存
        ├── cart/                # 购物车
        ├── coupon/              # 营销：领券 / 锁定 / 核销 / 过期
        ├── order/               # 订单：状态机 / 下单 / 关单
        ├── stock/               # 库存：预扣 / 确认 / 回补 / 流水
        ├── payment/             # 支付：收银台 / 回调幂等 / 资损防控
        ├── fulfillment/         # 履约：发货 / 签收 / 完成
        ├── refund/              # 售后：退款 / 库存回补
        ├── seckill/             # 秒杀：Redis 扣减 / 防重 / 异步下单
        ├── outbox/              # 本地消息表：发布 / 派发 / 重试 / 死信
        ├── recon/               # 对账：任务 / 差异 / T+1 定时
        ├── limiter/             # 限流注解 / 熔断器 / 混沌演练开关
        └── admin/               # 运营后台 / 定时任务 / 启动预热
```

---

## 五、与 JD 要求对照

| JD 要求 | 项目实现 |
|---|---|
| 订单状态流转 | 显式状态机 + 条件更新 + 状态流水（`order/OrderStateMachine.java`） |
| 库存防超卖 | Redis Lua + DB 条件更新 + 对账兜底（`stock/StockService.java`） |
| 分布式事务/最终一致性 | 本地消息表 outbox（`outbox/`，事务内写消息、重试、死信） |
| 幂等、防重 | Redis token + 幂等表 + 回调去重表 + 唯一索引（`docs/05`） |
| 重试补偿 | 消息指数退避重试 + 关单回补 + 库存对账兜底 |
| 对账 | 平台流水 vs 渠道账单，三类差异（`recon/ReconService.java`） |
| 秒杀/大促 | 限流 + Redis 扣减 + 一人一单 + 异步削峰（`seckill/`） |
| 限流降级熔断 | 滑动窗口限流注解 + 熔断器 + 营销降级 + 混沌演练（`limiter/`） |
| 稳定性保障 | traceId 全链路日志 / actuator 监控 / 压测脚本 / 故障演练开关 |
| 售后退款 | 退款状态机 + 原路退回 + 库存回补（`refund/`） |
