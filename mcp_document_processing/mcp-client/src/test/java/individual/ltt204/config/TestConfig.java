package individual.ltt204.config;

import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Assumptions;

import individual.ltt204.entities.Job;
import individual.ltt204.repository.ConcurrentHashMapKeyValueRepository;
import individual.ltt204.repository.IRepository;
import individual.ltt204.services.job.JobService;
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
        IRepository<String, Job> jobStorage = new ConcurrentHashMapKeyValueRepository<>();
        IRepository<String, Future<?>> futureStorageService = new ConcurrentHashMapKeyValueRepository<>();

        ThreadPoolExecutor pool = new ThreadPoolExecutor(2, 2, 0L, TimeUnit.MILLISECONDS,
                new LinkedBlockingQueue<Runnable>(2));
        JobService jobService = JobService.newBuilder()
                .jobRepository(jobStorage)
                .futureRepository(futureStorageService)
                .pool(pool)
                .build();

        return jobService;
    }
}
