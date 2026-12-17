package com.trademall.inventory.domain;

/**
 * 库存缓存端口：Redis 仅作"前置闸门 + 读缓存"，DB 是唯一事实源。
 * 实现（RedisStockCacheAdapter）保证：
 *  - 任何 Redis 异常吞掉不影响 DB 事务正确性
 *  - DB 变更成功后同步缓存，并注册 afterCompletion 补偿（事务回滚时逆转 Redis）
 *  - 缓存失真由 StockCacheResyncJob 周期自愈
 */
public interface StockCachePort {

    /**
     * 预扣闸门（stock_deduct.lua）：available→locked。
     * @return 1 成功；0 库存不足；-1 key 不存在（需懒加载后重试）
     */
    int deductGate(Long productId, int qty);

    void release(Long productId, int qty);

    void confirm(Long productId, int qty);

    void refund(Long productId, int qty);

    /** 确认回退（stock_confirm_cancel.lua）：locked+、total+ */
    void confirmCancel(Long productId, int qty);

    /** 退款回补回退（stock_restock_cancel.lua）：available-、total- */
    void restockCancel(Long productId, int qty);

    Integer getAvailable(Long productId);

    boolean exists(Long productId);

    void warmup(Stock stock);

    void warmupAll();

    /**
     * 注册本地事务补偿：事务未 COMMITTED 时执行逆操作（Redis 与 DB 的最终对齐靠 resync 兜底）。
     * 必须在事务同步管理器激活（@Transactional 内）时调用。
     */
    void compensateOnRollback(Runnable inverse);
}
