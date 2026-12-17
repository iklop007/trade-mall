-- 营销域种子数据（幂等，INSERT IGNORE）
INSERT IGNORE INTO t_coupon (id, name, type, threshold_amount, discount_amount, total_qty, issued_qty, per_user_limit, start_time, end_time, status) VALUES
(1, '新人专享券', 1, 99.00, 10.00, 500, 0, 1, DATE_SUB(NOW(), INTERVAL 7 DAY), DATE_ADD(NOW(), INTERVAL 30 DAY), 1),
(2, '全场通用券', 1, 299.00, 50.00, 200, 0, 1, DATE_SUB(NOW(), INTERVAL 7 DAY), DATE_ADD(NOW(), INTERVAL 30 DAY), 1),
(3, '数码家电券', 1, 999.00, 150.00, 50, 0, 1, DATE_SUB(NOW(), INTERVAL 7 DAY), DATE_ADD(NOW(), INTERVAL 30 DAY), 1),
(4, '大额神券', 1, 2000.00, 300.00, 20, 0, 1, DATE_SUB(NOW(), INTERVAL 7 DAY), DATE_ADD(NOW(), INTERVAL 30 DAY), 1);

-- 秒杀活动（进行中，含已售数据）
INSERT IGNORE INTO t_seckill_activity (id, name, product_id, seckill_price, stock_total, stock_sold, limit_per_user, start_time, end_time, status) VALUES
(1, '【双12年终盛典】iPhone 16 Pro Max 限时秒杀', 1, 7999.00, 10, 2, 1, DATE_SUB(NOW(), INTERVAL 1 HOUR), DATE_ADD(NOW(), INTERVAL 2 DAY), 1),
(2, '【茅台抢购专场】飞天53度 原价1499', 9, 1499.00, 5, 0, 1, DATE_SUB(NOW(), INTERVAL 1 HOUR), DATE_ADD(NOW(), INTERVAL 2 DAY), 1);
