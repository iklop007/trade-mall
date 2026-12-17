-- 退款回补：available 与 total 同时增加（商品已确认扣减后退回）
-- KEYS[1] = stock:{productId}
-- ARGV[1] = 数量
redis.call('HINCRBY', KEYS[1], 'available', tonumber(ARGV[1]))
redis.call('HINCRBY', KEYS[1], 'total', tonumber(ARGV[1]))
return 1
