-- 库存回补：locked -> available（关单释放 / G1 cancel）
-- KEYS[1] = stock:{productId}
-- ARGV[1] = 回补数量
redis.call('HINCRBY', KEYS[1], 'available', tonumber(ARGV[1]))
redis.call('HINCRBY', KEYS[1], 'locked', -tonumber(ARGV[1]))
return 1
