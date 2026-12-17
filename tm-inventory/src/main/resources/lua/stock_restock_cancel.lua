-- 退款回补回退（G3 stockRestock.cancel 逆迁移）：available 与 total 同时减少
-- KEYS[1] = stock:{productId}
-- ARGV[1] = 数量
redis.call('HINCRBY', KEYS[1], 'available', -tonumber(ARGV[1]))
redis.call('HINCRBY', KEYS[1], 'total', -tonumber(ARGV[1]))
return 1
