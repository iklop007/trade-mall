-- 演示用户（幂等，INSERT IGNORE）
INSERT IGNORE INTO t_user (id, nickname, phone) VALUES (1, '张三', '13800138000');
