package individual.ltt204.services.clients;

import java.util.List;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import individual.ltt204.entities.Heartbeat;
import individual.ltt204.repository.HeartbeatRepository;

public class HeartbeatService {
    private static final Logger log = LoggerFactory.getLogger(HeartbeatService.class);

    private final int fetchInterval;
    private final HeartbeatRepository heartbeatRepository;
    private final ScheduledThreadPoolExecutor schedulerExecutor;

    public HeartbeatService(int fetchInterval, HeartbeatRepository heartbeatRepository,
            ScheduledThreadPoolExecutor schedulerExecutor) {
        this.fetchInterval = fetchInterval;
        this.heartbeatRepository = heartbeatRepository;
        this.schedulerExecutor = schedulerExecutor;
    }

    public void start() {
        schedulerExecutor.scheduleWithFixedDelay(() -> {
            try {
                log.info("Getting heartbeats from Redis...");
                List<Heartbeat> heartbeats = heartbeatRepository.scan();
                log.info("Fetched " + heartbeats.size() + " heartbeats from Redis.");
                McpClientRegistry.getInstance().replaceAll(heartbeats);
            } catch (Exception e) {
                log.error("Failed to get heartbeats from repository", e);
            }
        }, 0, fetchInterval / 2, TimeUnit.SECONDS);
    }

    public void stop() {
        schedulerExecutor.shutdown();
        try {
            if (!schedulerExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                schedulerExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            schedulerExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
