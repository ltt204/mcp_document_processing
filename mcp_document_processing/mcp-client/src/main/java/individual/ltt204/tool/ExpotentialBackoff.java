package individual.ltt204.tool;

/**
 * A class that implements exponential backoff with optional jitter.
 */
public abstract class ExpotentialBackoff {
    protected final int maxRetries;
    protected final long initialDelay;
    protected final int factor;
    protected final boolean jitter;

    public ExpotentialBackoff(int maxRetries, long initialDelay, int factor, boolean jitter) {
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
            } catch (Exception e) {
                retries++;
                if (retries >= maxRetries) {
                    System.err.println("Max retries reached. Task failed. Exception: " + e.getMessage());
                    throw new RuntimeException("Max retries reached. Task failed.", e);
                }
                Thread.sleep(delay);
                delay = calculateDelay(retries);
            }
        }
    }
}
