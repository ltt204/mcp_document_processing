package individual.ltt204.tool;

import java.util.List;

import individual.ltt204.errors.job.WorkerErrorCode;
import io.grpc.StatusRuntimeException;

public class JobExpotentialBackoff extends ExpotentialBackoff {
    private JobExpotentialBackoff(newBuilder builder) {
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

        public ExpotentialBackoff build() {
            return new JobExpotentialBackoff(this);
        }
    }

    private boolean isRetryableStatus(String errorCode) {
        System.err.println("Checking if error code " + errorCode + " is retryable...");
        System.err.println("Retryable statuses: " + WorkerErrorCode.valueOf(errorCode));
        return WorkerErrorCode.getRetryableStatuses().contains(WorkerErrorCode.valueOf(errorCode));
    }

    @Override
    public void executeWithBackoff(Runnable task) throws InterruptedException {
        int retries = 0;
        long delay = calculateDelay(retries);

        if (jitter) {
            delay += (long) (Math.random() * initialDelay);
        }

        while (retries < maxRetries) {
            System.err.println("Attempt " + (retries + 1) + " of " + maxRetries);
            System.err.println("Waiting for " + delay + " milliseconds before retrying...");
            try {
                task.run();
                return; // Task succeeded, exit the method
            } catch (StatusRuntimeException e) {
                retries++;
                System.err.println("Caught StatusRuntimeException: " + e.getStatus().getCode() + " - "
                        + WorkerErrorCode.getJobStatus(e.getStatus().getCode()).getLabel() + " - "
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
