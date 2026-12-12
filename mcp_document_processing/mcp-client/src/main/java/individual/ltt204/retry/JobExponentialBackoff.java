package individual.ltt204.retry;

import org.slf4j.LoggerFactory;
import org.slf4j.Logger;

import individual.ltt204.errors.job.WorkerErrorCode;
import io.grpc.StatusRuntimeException;

public class JobExponentialBackoff extends ExponentialBackoff {
    private static final Logger log = LoggerFactory.getLogger(JobExponentialBackoff.class);

    private JobExponentialBackoff(newBuilder builder) {
        super(
                builder.maxRetries,
                builder.initialDelay,
                builder.factor,
                builder.jitter);
    }

    public static class newBuilder {
        private int maxRetries = 3;
        private long initialDelay = 1000; // in milliseconds
        private int factor = 2;
        private boolean jitter = false;

        public newBuilder setMaxRetries(int maxRetries) {
            this.maxRetries = maxRetries;
            return this;
        }

        public newBuilder setInitialDelay(long initialDelay) {
            this.initialDelay = initialDelay;
            return this;
        }

        public newBuilder setFactor(int factor) {
            this.factor = factor;
            return this;
        }

        public newBuilder setJitter(boolean jitter) {
            this.jitter = jitter;
            return this;
        }

        public ExponentialBackoff build() {
            return new JobExponentialBackoff(this);
        }
    }

    private boolean isRetryableStatus(String errorCode) {
        return WorkerErrorCode.getRetryableStatuses().contains(WorkerErrorCode.valueOf(errorCode));
    }

    @Override
    public void execute(Runnable task) throws InterruptedException, RuntimeException {
        int retries = 0;
        long delay = calculateDelay(retries);

        if (jitter) {
            delay += (long) (Math.random() * initialDelay);
        }

        while (retries < maxRetries) {
            log.info("Attempt " + (retries + 1) + " of " + maxRetries + "\nWaiting for " + delay
                    + " milliseconds before retrying...");
            try {
                task.run();
                return;
            } catch (StatusRuntimeException e) {
                retries++;
                log.info("Caught StatusRuntimeException: " + e.getStatus().getCode() + "\n - "
                        + WorkerErrorCode.getJobStatus(e.getStatus().getCode()).getLabel() + "\n - "
                        + WorkerErrorCode.getMessage(e.getStatus().getCode()));
                if (retries >= maxRetries || !isRetryableStatus(e.getStatus().getCode().name())) {
                    throw e;
                }

                Thread.sleep(delay);
                delay = calculateDelay(retries);
            }
        }
    }
}
