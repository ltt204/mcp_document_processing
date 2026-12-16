package individual.ltt204.config;

import java.time.Duration;
import java.util.concurrent.Future;

import individual.ltt204.entities.Job;
import individual.ltt204.repositories.ConcurrentHashMapRepository;
import individual.ltt204.repositories.IRepository;
import individual.ltt204.repositories.RedisRepository;
import individual.ltt204.services.redis.RedisSetService;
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

    public static RedisSetService getHeartbeatRepository() {
        int interval = Integer.parseInt(Config.getDotenv().get("REDIS_HEARTBEAT_INTERVAL_SECONDS", "3"));

        return new RedisSetService(getRedisClient());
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
