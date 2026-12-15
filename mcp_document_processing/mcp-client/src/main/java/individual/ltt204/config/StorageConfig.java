package individual.ltt204.config;

import java.time.Duration;
import java.util.concurrent.Future;

import individual.ltt204.entities.CallEntry;
import individual.ltt204.entities.Job;
import individual.ltt204.repository.ConcurrentHashMapKeyValueStore;
import individual.ltt204.repository.IRepository;
import individual.ltt204.repository.KeyValueStore;
import individual.ltt204.repository.RedisKeyValueStore;
import individual.ltt204.services.storage.ActiveFutureStorageService;
import redis.clients.jedis.ConnectionPoolConfig;
import redis.clients.jedis.DefaultJedisClientConfig;
import redis.clients.jedis.RedisClient;

public class StorageConfig {

    public static KeyValueStore<String, Job> getJobStorageService() {
        KeyValueStore<String, Job> jobStorage = new RedisKeyValueStore<>(
                getRedisClient(),
                "jobs:", Job.class, 3, 3600);

        return jobStorage;
    }

    public static IRepository<Future<?>> getFutureActiveStorageService() {
        return new ActiveFutureStorageService(new ConcurrentHashMapKeyValueStore<>());
    }

    public static KeyValueStore<String, CallEntry> getCallEntryStorageService() {
        KeyValueStore<String, CallEntry> callEntryStorage = new RedisKeyValueStore<>(
                getRedisClient(),
                "calls:", CallEntry.class, 3, 3600);

        return callEntryStorage;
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
