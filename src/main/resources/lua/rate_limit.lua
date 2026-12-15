-- 滑动窗口限流（ZSET 实现）
-- KEYS[1] = ratelimit:{key}
-- ARGV[1] = 当前时间戳(ms)
-- ARGV[2] = 窗口大小(s)
-- ARGV[3] = 窗口内最大请求数
-- ARGV[4] = 本次请求唯一 member
-- 返回 1 放行，0 限流
local now = tonumber(ARGV[1])
local window = tonumber(ARGV[2])
local limit = tonumber(ARGV[3])
-- 清理窗口外的历史请求
redis.call('ZREMRANGEBYSCORE', KEYS[1], 0, now - window * 1000)
local count = redis.call('ZCARD', KEYS[1])
if count >= limit then
    return 0
end
redis.call('ZADD', KEYS[1], now, ARGV[4])
redis.call('PEXPIRE', KEYS[1], window * 1000)
return 1
