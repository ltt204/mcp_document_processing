package individual.ltt204.retry;

import org.slf4j.LoggerFactory;
import org.slf4j.Logger;

/**
 * A class that implements exponential backoff with optional jitter.
 */
public abstract class ExponentialBackoff {
    private static final Logger log = LoggerFactory.getLogger(ExponentialBackoff.class);

    protected final int maxRetries;
    protected final long initialDelay;
    protected final int factor;
    protected final boolean jitter;

    public ExponentialBackoff(int maxRetries, long initialDelay, int factor, boolean jitter) {
        this.maxRetries = maxRetries;
        this.initialDelay = initialDelay;
        this.factor = factor;
        this.jitter = jitter;
    }

    public long calculateDelay(int retries) {
        long delay = initialDelay * (long) Math.pow(factor, retries);
        if (jitter) {
            delay += (long) (Math.random() * initialDelay);
        }
        return delay;
    }

    public void execute(Runnable task) throws InterruptedException {
        int retries = 0;
        long delay = calculateDelay(retries);

        if (jitter) {
            delay += (long) (Math.random() * initialDelay);
        }

        while (retries < maxRetries) {
            log.info("Attempt " + (retries + 1) + " of " + maxRetries);
            log.info("Waiting for " + delay + " milliseconds before retrying...");
            try {
                task.run();
                return;
            } catch (Exception e) {
                retries++;
                if (retries >= maxRetries) {
                    log.info("Max retries reached. Task failed. Exception: " + e.getMessage());
                    throw new RuntimeException("Max retries reached. Task failed.", e);
                }
                Thread.sleep(delay);
                delay = calculateDelay(retries);
            }
        }
    }
}
