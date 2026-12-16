package individual.ltt204.services.redis;

import java.util.concurrent.TimeUnit;

import individual.ltt204.entities.Heartbeat;
import redis.clients.jedis.RedisClient;

public class RedisSetService {

    private final RedisClient redisClient;

    public RedisSetService(RedisClient redisClient) {
        this.redisClient = redisClient;
    }

    public long addToSet(String key, Heartbeat value, int timeToLive, TimeUnit timeUnit) {
        long result = redisClient.sadd(key, value.toString());
        redisClient.expire(key, (int) timeUnit.toSeconds(timeToLive));
        return result;
    }

    public int removeFromSet(String key, String value) {
        // Implementation to remove a value from a Redis set
        return 0; // Placeholder return value
    }

    public int getSetSize(String key) {
        // Implementation to get the size of a Redis set
        return 0; // Placeholder return value
    }
}
