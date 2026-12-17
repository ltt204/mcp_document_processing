package individual.ltt204.config;

import java.time.Duration;
import java.util.concurrent.Future;

import individual.ltt204.entities.Job;
import individual.ltt204.repositories.HeartbeatRepository;
import individual.ltt204.repositories.abstraction.ConcurrentHashMapRepository;
import individual.ltt204.repositories.abstraction.IRepository;
import individual.ltt204.repositories.abstraction.RedisRepository;
import redis.clients.jedis.ConnectionPoolConfig;
import redis.clients.jedis.DefaultJedisClientConfig;
import redis.clients.jedis.RedisClient;

public class StorageConfig {
    public static IRepository<String, Future<?>> getFutureRepository() {
        return new ConcurrentHashMapRepository<>();
    }

    public static IRepository<String, Job> getIdempotencyRepository() {
        int maxRetries = Integer.parseInt(Config.getDotenv().get("REDIS_MAX_RETRIES", "3"));
        int expirationSeconds = Integer.parseInt(Config.getDotenv().get("JOB_IDEMPOTENCY_TTL_SECONDS", "86400"));

        return new RedisRepository<>(getRedisClient(),
                "worker:jobs:", Job.class, maxRetries, expirationSeconds);
    }

    public static HeartbeatRepository getHeartbeatRepository() {
        int timeToLive = Integer.parseInt(Config.getDotenv().get("WORKER_HEARTBEAT_TTL_SECONDS", "5"));

        return new HeartbeatRepository(getRedisClient(), timeToLive);
    }

    public static ConnectionPoolConfig getRedisPoolConfig() {
        ConnectionPoolConfig poolConfig = new ConnectionPoolConfig();

        poolConfig.setMaxTotal(8);
        poolConfig.setMaxIdle(8);
        poolConfig.setMinIdle(0);

        poolConfig.setBlockWhenExhausted(true);
        poolConfig.setMaxWait(Duration.ofSeconds(1));

        poolConfig.setTestWhileIdle(true);
        poolConfig.setTimeBetweenEvictionRuns(Duration.ofSeconds(1));

        return poolConfig;
    }

    public static RedisClient getRedisClient() {
        String redisHost = Config.getDotenv().get("REDIS_HOST");
        int redisPort = Integer.parseInt(Config.getDotenv().get("REDIS_PORT"));
        String redisPassword = Config.getDotenv().get("REDIS_PASSWORD");

        RedisClient redisClient = RedisClient.builder()
                .hostAndPort(redisHost, redisPort)
                .clientConfig(DefaultJedisClientConfig.builder()
                        .password(redisPassword)
                        .build())
                .poolConfig(getRedisPoolConfig())
                .build();

        return redisClient;
    }
}
