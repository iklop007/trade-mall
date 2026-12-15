-- =====================================================================
-- trade_mall 种子数据（幂等，INSERT IGNORE 可重复执行）
-- =====================================================================

-- 演示用户
INSERT IGNORE INTO t_user (id, nickname, phone) VALUES (1, '张三', '13800138000');

-- 商品分类（参考京东分类体系）
INSERT IGNORE INTO t_category (id, name, sort) VALUES
(1, '手机数码', 1),
(2, '电脑办公', 2),
(3, '家用电器', 3),
(4, '美妆护肤', 4),
(5, '服饰鞋包', 5),
(6, '食品生鲜', 6);

-- 商品（主图由前端本地 SVG 提供，离线可用）
INSERT IGNORE INTO t_product (id, title, subtitle, category_id, price, original_price, main_image, detail, sales, status) VALUES
(1,  'Apple iPhone 16 Pro Max 256GB 原色钛金属', 'A18 Pro 芯片 | 4800万像素三摄 | 超长续航', 1, 8999.00, 9999.00, '/img/p1.svg', '6.9 英寸超视网膜 XDR 显示屏，A18 Pro 芯片，支持 Apple Intelligence，钛金属边框，IP68 防水。', 102354, 1),
(2,  '华为 Mate 70 Pro 12GB+512GB 曜石黑', '卫星通信 | 昆仑玻璃 | 鸿蒙NEXT', 1, 6999.00, 7499.00, '/img/p2.svg', '6.9 英寸 OLED 屏，麒麟旗舰芯片，卫星通信，昆仑玻璃，鸿蒙 NEXT 操作系统。', 88321, 1),
(3,  '小米 15 Ultra 16GB+1TB 白色', '徕卡光学 | 2K微曲屏 | 骁龙旗舰', 1, 6499.00, 6999.00, '/img/p3.svg', '徕卡光学全焦段四摄，2K 微曲屏，骁龙旗舰平台，120W 有线快充。', 65120, 1),
(4,  'MacBook Air 13英寸 M4芯片 16G+512G', 'M4芯片 | 18小时续航 | 1.24kg超轻', 2, 7999.00, 8999.00, '/img/p4.svg', 'Apple M4 芯片，13.6 英寸 Liquid 视网膜屏，18 小时续航，仅重 1.24kg。', 45678, 1),
(5,  '戴森 Dyson HD16 智能吹风机', '智能温控 | 快速干发 | 恒温护发', 3, 3199.00, 3499.00, '/img/p5.svg', 'V9 数码马达，智能温控每秒监测 40 余次，快速干发不伤发。', 32110, 1),
(6,  '索尼 WH-1000XM6 头戴式降噪耳机', 'AI降噪 | 40小时续航 | 轻量设计', 3, 2899.00, 3299.00, '/img/p6.svg', '新一代 AI 降噪芯片，40 小时续航，仅 250g，Hi-Res 认证音质。', 27654, 1),
(7,  'SK-II 神仙水 230ml 经典礼盒装', 'PITERA™精华 | 保湿提亮 | 官方正品', 4, 1690.00, 1890.00, '/img/p7.svg', '蕴含超过 90% PITERA™，改善肌肤纹理，提亮肤色，保湿滋润。', 152309, 1),
(8,  '耐克 Nike Air Force 1 ''07 经典板鞋', '经典百搭 | 舒适缓震 | 正品保障', 5, 749.00, 899.00, '/img/p8.svg', '经典 AF1 鞋型，Air 气垫缓震，头层牛皮，百搭出街首选。', 98320, 1),
(9,  '贵州茅台 飞天53度 500ml 酱香型白酒', '酱香突出 | 幽雅细腻 | 正品溯源', 6, 1499.00, 2688.00, '/img/p9.svg', '茅台镇核心产区，53 度酱香型白酒，酒体醇厚，回味悠长。', 25431, 1),
(10, '三只松鼠 坚果大礼包 30袋装 1785g', '每日坚果 | 新鲜直采 | 年货必备', 6, 99.00, 158.00, '/img/p10.svg', '30 袋独立小包，6 种坚果 3 种果干科学配比，新鲜直采。', 256789, 1),
(11, '优衣库 男装 轻羽绒夹克 可便携收纳', '轻暖便携 | 防泼水 | 可收纳设计', 5, 499.00, 699.00, '/img/p11.svg', '90% 含绒量，仅重 200g，附收纳袋，秋冬通勤首选。', 42310, 1),
(12, '罗技 MX Master 3S 无线鼠标', '8K DPI | 静音按键 | 跨设备流转', 2, 699.00, 899.00, '/img/p12.svg', '8K DPI 传感器，MagSpeed 电磁滚轮，静音按键，三设备无缝切换。', 33456, 1);

-- 库存
INSERT IGNORE INTO t_stock (product_id, total_stock, available_stock, locked_stock) VALUES
(1, 100, 100, 0), (2, 100, 100, 0), (3, 100, 100, 0), (4, 100, 100, 0),
(5, 100, 100, 0), (6, 100, 100, 0), (7, 500, 500, 0), (8, 500, 500, 0),
(9, 50, 50, 0), (10, 1000, 1000, 0), (11, 300, 300, 0), (12, 200, 200, 0);

-- 优惠券
INSERT IGNORE INTO t_coupon (id, name, type, threshold_amount, discount_amount, total_qty, issued_qty, per_user_limit, start_time, end_time, status) VALUES
(1, '新人专享券', 1, 99.00, 10.00, 500, 0, 1, DATE_SUB(NOW(), INTERVAL 7 DAY), DATE_ADD(NOW(), INTERVAL 30 DAY), 1),
(2, '全场通用券', 1, 299.00, 50.00, 200, 0, 1, DATE_SUB(NOW(), INTERVAL 7 DAY), DATE_ADD(NOW(), INTERVAL 30 DAY), 1),
(3, '数码家电券', 1, 999.00, 150.00, 50, 0, 1, DATE_SUB(NOW(), INTERVAL 7 DAY), DATE_ADD(NOW(), INTERVAL 30 DAY), 1),
(4, '大额神券', 1, 2000.00, 300.00, 20, 0, 1, DATE_SUB(NOW(), INTERVAL 7 DAY), DATE_ADD(NOW(), INTERVAL 30 DAY), 1);

-- 秒杀活动（进行中，含已售数据）
INSERT IGNORE INTO t_seckill_activity (id, name, product_id, seckill_price, stock_total, stock_sold, limit_per_user, start_time, end_time, status) VALUES
(1, '【双12年终盛典】iPhone 16 Pro Max 限时秒杀', 1, 7999.00, 10, 2, 1, DATE_SUB(NOW(), INTERVAL 1 HOUR), DATE_ADD(NOW(), INTERVAL 2 DAY), 1),
(2, '【茅台抢购专场】飞天53度 原价1499', 9, 1499.00, 5, 0, 1, DATE_SUB(NOW(), INTERVAL 1 HOUR), DATE_ADD(NOW(), INTERVAL 2 DAY), 1);
