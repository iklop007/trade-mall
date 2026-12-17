-- 库存确认扣减：支付成功后 locked 清零，total 减少
-- KEYS[1] = stock:{productId}
-- ARGV[1] = 数量
redis.call('HINCRBY', KEYS[1], 'locked', -tonumber(ARGV[1]))
redis.call('HINCRBY', KEYS[1], 'total', -tonumber(ARGV[1]))
return 1
