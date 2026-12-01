package individual.ltt204.config;

import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Assumptions;

import individual.ltt204.entities.Job;
import individual.ltt204.fakes.FakeMcpClient;
import individual.ltt204.services.job.JobService;
import individual.ltt204.services.storage.ActiveFutureStorageService;
import individual.ltt204.services.storage.IStorageService;
import individual.ltt204.services.storage.JobStorageService;
import individual.ltt204.services.storage.methods.ConcurrentHashMapKeyValueStore;
import individual.ltt204.services.storage.methods.KeyValueStore;
import redis.clients.jedis.RedisClient;

public class TestConfig {
    public static RedisClient getRedisClient() {
        RedisClient redisClient = RedisClient.create(
                System.getProperty("redis.url", "redis://:ltt204@localhost:6379"));
        try {
            Assumptions.assumeTrue("PONG".equals(redisClient.ping()),
                    "Redis is not available at the configured redis.url");
        } catch (RuntimeException exception) {
            redisClient.close();
            redisClient = null;
            Assumptions.abort("Redis is not available at the configured redis.url");
        }
        return redisClient;
    }

    public static JobService getJobService() {
        KeyValueStore<String, Job> jobStorage = new ConcurrentHashMapKeyValueStore<>();
        IStorageService<Future<?>> futureStorageService = new ActiveFutureStorageService(
                new ConcurrentHashMapKeyValueStore<>());

        JobStorageService jobStorageService = new JobStorageService(jobStorage);

        ThreadPoolExecutor pool = new ThreadPoolExecutor(2, 2, 0L, TimeUnit.MILLISECONDS,
                new LinkedBlockingQueue<Runnable>(2));
        JobService jobService = new JobService.JobServiceBuilder()
                .jobStorageService(jobStorageService)
                .futureStorageService(futureStorageService)
                .pool(pool)
                .mcpClient(new FakeMcpClient(null)) // Not needed for this test
                .build();

        return jobService;
    }
}
