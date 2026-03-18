-- KEYS[1] = stockKey
-- KEYS[2] = orderKey
-- ARGV[1] = userId

local removed = redis.call('SREM', KEYS[2], ARGV[1])
if removed == 1 then
  redis.call('INCRBY', KEYS[1], 1)
  return 1
end
return 0