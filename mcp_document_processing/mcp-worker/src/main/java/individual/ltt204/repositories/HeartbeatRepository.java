package individual.ltt204.repositories;

import individual.ltt204.entities.Heartbeat;
import individual.ltt204.repositories.abstraction.RedisRepository;
import redis.clients.jedis.RedisClient;

public class HeartbeatRepository extends RedisRepository<String, Heartbeat> {
    public HeartbeatRepository(RedisClient redisClient, int expirationSeconds) {
        super(redisClient, "worker:heartbeats:", Heartbeat.class, 3, 5);
    }

}
