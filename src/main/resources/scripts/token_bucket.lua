-- Token Bucket, chạy nguyên khối trên Redis nên hai request cùng lúc không lấy trùng một token.
-- KEYS[1]: key của bucket (hash {tokens, ts})
-- ARGV[1]: capacity (số token tối đa)
-- ARGV[2]: số token nạp mỗi giây
-- Trả về {được phép 1/0, số token còn (làm tròn xuống), số ms phải chờ đến khi có token}
local capacity = tonumber(ARGV[1])
local rate = tonumber(ARGV[2])

-- Giờ lấy từ Redis để các instance BE lệch giờ nhau vẫn tính đúng
local t = redis.call('TIME')
local now = tonumber(t[1]) * 1000 + math.floor(tonumber(t[2]) / 1000)

local data = redis.call('HMGET', KEYS[1], 'tokens', 'ts')
local tokens = tonumber(data[1])
local ts = tonumber(data[2])
if tokens == nil or ts == nil then
    tokens = capacity
    ts = now
end

-- Nạp thêm token theo thời gian đã trôi, không vượt capacity
local elapsed = math.max(0, now - ts)
tokens = math.min(capacity, tokens + elapsed * rate / 1000)

local allowed = 0
local retryAfterMs = 0
if tokens >= 1 then
    tokens = tokens - 1
    allowed = 1
else
    retryAfterMs = math.ceil((1 - tokens) * 1000 / rate)
end

redis.call('HSET', KEYS[1], 'tokens', tostring(tokens), 'ts', tostring(now))
-- Hết hạn sau thời gian nạp đầy bucket + 1 giây: client ngừng gọi thì key tự mất
redis.call('PEXPIRE', KEYS[1], math.ceil(capacity * 1000 / rate) + 1000)

return {allowed, math.floor(tokens), retryAfterMs}
