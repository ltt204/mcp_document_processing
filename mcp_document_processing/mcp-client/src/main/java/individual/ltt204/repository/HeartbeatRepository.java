package individual.ltt204.repository;

import individual.ltt204.entities.Heartbeat;
import individual.ltt204.repository.abstraction.RedisRepository;
import redis.clients.jedis.RedisClient;

public class HeartbeatRepository extends RedisRepository<String, Heartbeat> {
    public HeartbeatRepository(RedisClient redisClient, String keyPrefix) {
        super(redisClient, keyPrefix, Heartbeat.class, 3, 0);
    }
}
