-- 库存预扣回滚：locked -> available（下单 DB 失败时补偿 Redis）
-- KEYS[1] = stock:{productId}
-- ARGV[1] = 数量
redis.call('HINCRBY', KEYS[1], 'available', tonumber(ARGV[1]))
redis.call('HINCRBY', KEYS[1], 'locked', -tonumber(ARGV[1]))
return 1
