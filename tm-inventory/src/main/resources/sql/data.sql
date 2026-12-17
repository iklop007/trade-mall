-- 库存种子数据（幂等，INSERT IGNORE）
INSERT IGNORE INTO t_stock (product_id, total_stock, available_stock, locked_stock) VALUES
(1, 100, 100, 0), (2, 100, 100, 0), (3, 100, 100, 0), (4, 100, 100, 0),
(5, 100, 100, 0), (6, 100, 100, 0), (7, 500, 500, 0), (8, 500, 500, 0),
(9, 50, 50, 0), (10, 1000, 1000, 0), (11, 300, 300, 0), (12, 200, 200, 0);
