package individual.ltt204.repository;

import java.util.List;

import individual.ltt204.entities.Job;
import individual.ltt204.entities.JobStatus;
import individual.ltt204.repository.abstraction.RedisRepository;
import redis.clients.jedis.AbstractTransaction;
import redis.clients.jedis.RedisClient;
import redis.clients.jedis.Response;
import redis.clients.jedis.params.SetParams;

public class JobRepository extends RedisRepository<String, Job> {

    public JobRepository(RedisClient redisClient, String keyPrefix, Class<Job> valueType, int maxRetries,
            int expirationSeconds) {
        super(redisClient, keyPrefix, valueType, maxRetries, expirationSeconds);
    }

    @Override
    public boolean computeIfPresent(String key, Job value) {
        for (int i = 0; i < maxRetries; i++) {
            try (AbstractTransaction atx = redisClient.transaction(false)) {
                String redisKey = keyPrefix + key.toString();
                atx.watch(redisKey);

                Response<String> currentValue = atx.get(redisKey);

                if (currentValue.get() == null) {
                    return false; // Key is not present, nothing to compute
                }
                Job existedJob = objectMapper.readValue(currentValue.get(), valueType);

                if (JobStatus.FINAL_STATES.contains(existedJob.status())) {
                    atx.unwatch();
                    return false; // Condition not satisfied, nothing to compute
                }

                String newValueJson = objectMapper.writeValueAsString(value);

                atx.multi();
                atx.set(redisKey, newValueJson, SetParams.setParams().ex(expirationSeconds));
                List<Object> result = atx.exec();

                if (result == null) {
                    // Transaction failed due to a watch condition, retry
                    continue;
                }

                return true;
            } catch (Exception e) {
                log.error("Error during computeIfPresent: " + e.getMessage());
                try {
                    Thread.sleep(100); // Sleep for 100 milliseconds before retrying
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt(); // Restore interrupted status
                    throw new RuntimeException("Thread interrupted during retry", ie);
                }
            }
        }
        // Failed to computeIfPresent after serveral retries
        throw new RuntimeException("Server is busy or unavailable.");
    }
}