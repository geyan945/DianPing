-- KEYS[1] = stockKey  dp:seckill:stock:{voucherId}
-- KEYS[2] = orderKey  dp:seckill:order:{voucherId}
-- ARGV[1] = userId

local stock = tonumber(redis.call('GET', KEYS[1]))
if stock == nil then
  return 3
end
if stock <= 0 then
  return 1
end
if redis.call('SISMEMBER', KEYS[2], ARGV[1]) == 1 then
  return 2
end
redis.call('DECRBY', KEYS[1], 1)
redis.call('SADD', KEYS[2], ARGV[1])
return 0