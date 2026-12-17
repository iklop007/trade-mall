-- 秒杀库存扣减：原子 DECR
-- KEYS[1] = seckill:stock:{activityId}
-- 返回 1 成功，0 已售罄，-1 未预热
local stock = redis.call('GET', KEYS[1])
if not stock then
    return -1
end
if tonumber(stock) <= 0 then
    return 0
end
redis.call('DECR', KEYS[1])
return 1
