-- 库存预扣：available -> locked
-- KEYS[1] = stock:{productId} (hash: available/locked)
-- ARGV[1] = 扣减数量
-- 返回 1 成功，0 库存不足
local available = redis.call('HGET', KEYS[1], 'available')
if not available or tonumber(available) < tonumber(ARGV[1]) then
    return 0
end
redis.call('HINCRBY', KEYS[1], 'available', -tonumber(ARGV[1]))
redis.call('HINCRBY', KEYS[1], 'locked', tonumber(ARGV[1]))
return 1
