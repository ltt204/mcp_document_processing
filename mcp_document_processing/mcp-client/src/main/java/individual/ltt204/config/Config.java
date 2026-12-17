package individual.ltt204.config;

import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import individual.ltt204.retry.ExponentialBackoff;
import individual.ltt204.retry.JobExponentialBackoff;
import io.github.cdimascio.dotenv.Dotenv;
import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.server.transport.StdioServerTransportProvider;
import io.modelcontextprotocol.spec.McpSchema.ServerCapabilities;
import tools.jackson.databind.ObjectMapper;

public class Config {
    public static ThreadPoolExecutor getJobExecutor(int corePoolSize, int maximumPoolSize, int queueCapacity) {
        return new ThreadPoolExecutor(corePoolSize, maximumPoolSize, 0L, TimeUnit.MILLISECONDS,
                new LinkedBlockingQueue<Runnable>(queueCapacity));
    }

    public static ScheduledExecutorService getJobScheduler() {
        return Executors.newSingleThreadScheduledExecutor();
    }

    public static ServerCapabilities getServerCapabilities() {
        return ServerCapabilities.builder()
                .tools(true) // Enable tool support with list changes
                .build();
    }

    public static StdioServerTransportProvider getStdioServerTransportProvider() {
        return new StdioServerTransportProvider(McpJsonDefaults.getMapper());
    }

    public static ObjectMapper getObjectMapper() {
        return new ObjectMapper();
    }

    public static Dotenv getDotenv() {
        return Dotenv.configure().ignoreIfMissing().load();
    }

    public static ExponentialBackoff getExpotentialBackoff(
            int maxRetries, long initialDelay, int factor, boolean jitter) {
        return new JobExponentialBackoff.newBuilder()
                .setMaxRetries(maxRetries)
                .setInitialDelay(initialDelay)
                .setFactor(factor)
                .setJitter(jitter)
                .build();
    }

    public static ScheduledThreadPoolExecutor getHeartbeatExecutor(int corePoolSize, int maximumPoolSize,
            int queueCapacity) {
        return new ScheduledThreadPoolExecutor(corePoolSize, Executors.defaultThreadFactory());
    }

    public static int getHeartbeatTimeToLive() {
        String ttlStr = getDotenv().get("HEARTBEAT_TTL");
        if (ttlStr == null) {
            throw new IllegalArgumentException("HEARTBEAT_TTL environment variable is not set.");
        }
        try {
            return Integer.parseInt(ttlStr);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("HEARTBEAT_TTL environment variable must be an integer.", e);
        }
    }
}
