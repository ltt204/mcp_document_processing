package individual.ltt204.services.heartbeat;

import java.util.concurrent.ScheduledThreadPoolExecutor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import individual.ltt204.entities.Heartbeat;
import individual.ltt204.entities.WorkerStatus;
import individual.ltt204.repositories.HeartbeatRepository;

public class HeartbeatService {
    private static final Logger log = LoggerFactory.getLogger(HeartbeatService.class);

    private final String workerId;
    private final int timeToLive;
    private final String workerAddress;
    private final HeartbeatRepository heartbeatRepository;
    private final ScheduledThreadPoolExecutor schedulerExecutor;

    private HeartbeatService(Builder builder) {
        this.workerId = builder.workerId;
        this.timeToLive = builder.timeToLive;
        this.workerAddress = builder.workerAddress;
        this.heartbeatRepository = builder.heartbeatRepository;
        this.schedulerExecutor = builder.schedulerExecutor;
    }

    public static Builder newBuilder() {
        return new Builder();
    }

    public static class Builder {
        private String workerId;
        private int timeToLive;
        private String workerAddress;
        private HeartbeatRepository heartbeatRepository;
        private ScheduledThreadPoolExecutor schedulerExecutor;

        public Builder setWorkerId(String workerId) {
            this.workerId = workerId;
            return this;
        }

        public Builder setTimeToLive(int timeToLive) {
            this.timeToLive = timeToLive;
            return this;
        }

        public Builder setWorkerAddress(String workerAddress) {
            this.workerAddress = workerAddress;
            return this;
        }

        public Builder setHeartbeatRepository(HeartbeatRepository heartbeatRepository) {
            this.heartbeatRepository = heartbeatRepository;
            return this;
        }

        public Builder setSchedulerExecutor(ScheduledThreadPoolExecutor schedulerExecutor) {
            this.schedulerExecutor = schedulerExecutor;
            return this;
        }

        public HeartbeatService build() {
            return new HeartbeatService(this);
        }
    }

    public void start() {
        schedulerExecutor.scheduleAtFixedRate(() -> {
            try {
                heartbeatRepository.compute(workerId,
                        new Heartbeat(workerId, WorkerStatus.IDLE,
                                workerAddress, System.currentTimeMillis()));
                log.info("Heartbeat sent for worker: " + workerId);
            } catch (Exception e) {
                log.error("Failed to send heartbeat for worker: " + workerId, e);
            }
        }, 0, timeToLive / 2, java.util.concurrent.TimeUnit.SECONDS);
    }

    public void setStatus(WorkerStatus newStatus) {
        try {
            heartbeatRepository.compute(workerId, new Heartbeat(workerId, newStatus,
                    workerAddress, System.currentTimeMillis()));
            log.info("Worker status flipped to: " + newStatus);
        } catch (Exception e) {
            log.error("Failed to flip worker status for worker: " + workerId, e);
        }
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
