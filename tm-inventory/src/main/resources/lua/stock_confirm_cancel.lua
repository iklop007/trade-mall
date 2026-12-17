-- 库存确认回退（G2 stockConfirm.cancel 逆迁移）：locked 与 total 恢复
-- KEYS[1] = stock:{productId}
-- ARGV[1] = 数量
redis.call('HINCRBY', KEYS[1], 'locked', tonumber(ARGV[1]))
redis.call('HINCRBY', KEYS[1], 'total', tonumber(ARGV[1]))
return 1
