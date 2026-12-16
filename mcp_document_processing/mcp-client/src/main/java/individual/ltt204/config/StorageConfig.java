package individual.ltt204.config;

import java.time.Duration;
import java.util.concurrent.Future;

import individual.ltt204.entities.CallEntry;
import individual.ltt204.entities.Job;
import individual.ltt204.repository.HeartbeatRepository;
import individual.ltt204.repository.JobRepository;
import individual.ltt204.repository.abstraction.ConcurrentHashMapRepository;
import individual.ltt204.repository.abstraction.IRepository;
import individual.ltt204.repository.abstraction.RedisRepository;
import redis.clients.jedis.ConnectionPoolConfig;
import redis.clients.jedis.DefaultJedisClientConfig;
import redis.clients.jedis.RedisClient;

public class StorageConfig {

    public static IRepository<String, Job> getJobRepository() {
        IRepository<String, Job> jobStorage = new JobRepository(
                getRedisClient(),
                "client:jobs:", Job.class, 3, 3600);

        return jobStorage;
    }

    public static IRepository<String, Future<?>> getFutureRepository() {
        return new ConcurrentHashMapRepository<>();
    }

    public static IRepository<String, CallEntry> getCallEntryRepository() {
        IRepository<String, CallEntry> callEntryStorage = new RedisRepository<>(
                getRedisClient(),
                "client:calls:", CallEntry.class, 3, 3600);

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

    public static HeartbeatRepository getHeartbeatRepository() {
        return new HeartbeatRepository(getRedisClient(), "worker:heartbeats:");
    }
}
