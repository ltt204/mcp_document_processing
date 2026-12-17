package individual.ltt204.repositories;

import java.util.List;

import individual.ltt204.entities.Heartbeat;
import individual.ltt204.enums.WorkerStatus;
import individual.ltt204.repositories.abstraction.RedisRepository;
import redis.clients.jedis.AbstractTransaction;
import redis.clients.jedis.RedisClient;
import redis.clients.jedis.params.SetParams;

public class HeartbeatRepository extends RedisRepository<String, Heartbeat> {
    public HeartbeatRepository(RedisClient redisClient, int expirationSeconds) {
        super(redisClient, "worker:heartbeats:", Heartbeat.class, 3, 5);
    }

    @Override
    public boolean compute(String workerId, Heartbeat value) {
        for (int i = 0; i < maxRetries; i++) {
            try (AbstractTransaction atx = redisClient.transaction(false)) {
                String redisKey = keyPrefix + workerId;
                atx.watch(redisKey);

                atx.multi();
                Heartbeat existingHeartbeat = get(workerId);

                /*
                 * If the heartbeat does not exist
                 * or it existed but the status is null and the new value's status is also null,
                 * set the status to IDLE --> We can implicitly assume this action is from the
                 * HeartbeatService, which only care about is the worker is alive or not.
                 *
                 * The ParsingService is the one owning the status of the worker, so if the
                 * worker's status is needed to be updated, it should be done by the
                 * ParsingService.
                 */
                if (existingHeartbeat == null || (existingHeartbeat.getStatus() == null && value.getStatus() == null)) {
                    value.setStatus(WorkerStatus.IDLE);
                } else if (existingHeartbeat.getStatus() != null) {
                    if (value.getStatus() == null) {
                        value.setStatus(existingHeartbeat.getStatus());
                    } else {
                        // keep the new status if it's not null
                    }
                }

                String newValueJson = objectMapper.writeValueAsString(value);

                atx.set(redisKey, newValueJson, SetParams.setParams().ex(expirationSeconds));
                List<Object> result = atx.exec();

                if (result == null) {
                    // Transaction failed due to a watch condition, retry
                    continue;
                }

                return true;
            } catch (Exception e) {
                // Handle the exception (e.g., log it)
                System.err.println("Error during compute: " + e.getMessage());
                // Optionally, you can add a small delay before retrying
                try {
                    Thread.sleep(100); // Sleep for 100 milliseconds before retrying
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt(); // Restore interrupted status
                    throw new RuntimeException("Thread interrupted during retry", ie);
                }
            }
        }

        throw new RuntimeException("Failed to compute after " + maxRetries + " retries");
    }
}
