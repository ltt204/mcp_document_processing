package individual.ltt204.services.heartbeat;

import java.util.concurrent.ScheduledThreadPoolExecutor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import individual.ltt204.entities.Heartbeat;
import individual.ltt204.entities.WorkerStatus;
import individual.ltt204.services.redis.RedisSetService;

public class HeartbeatService {
    private static final Logger log = LoggerFactory.getLogger(HeartbeatService.class);

    private final String workerId;
    private final int timeToLive;
    private final RedisSetService heartbeatRepository;
    private final ScheduledThreadPoolExecutor schedulerExecutor;

    public HeartbeatService(String workerId, int timeToLive, RedisSetService heartbeatRepository,
            ScheduledThreadPoolExecutor schedulerExecutor) {
        this.workerId = workerId;
        this.timeToLive = timeToLive;
        this.heartbeatRepository = heartbeatRepository;
        this.schedulerExecutor = schedulerExecutor;
    }

    public void start() {
        schedulerExecutor.scheduleAtFixedRate(() -> {
            try {
                heartbeatRepository.addToSet(workerId,
                        new Heartbeat(workerId, WorkerStatus.IDLE, System.currentTimeMillis()), timeToLive,
                        java.util.concurrent.TimeUnit.SECONDS);
                log.info("Heartbeat sent for worker: " + workerId);
            } catch (Exception e) {
                log.error("Failed to send heartbeat for worker: " + workerId, e);
            }
        }, 0, timeToLive / 2, java.util.concurrent.TimeUnit.SECONDS);
    }

    public void stop() {
        schedulerExecutor.shutdown();
        try {
            if (!schedulerExecutor.awaitTermination(5, java.util.concurrent.TimeUnit.SECONDS)) {
                schedulerExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            schedulerExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
