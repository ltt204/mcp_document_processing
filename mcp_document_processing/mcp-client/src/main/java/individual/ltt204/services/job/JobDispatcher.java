package individual.ltt204.services.job;

import java.util.concurrent.atomic.AtomicInteger;

import org.slf4j.LoggerFactory;
import org.slf4j.Logger;

import individual.ltt204.entities.Job;
import individual.ltt204.services.clients.McpClient;
import individual.ltt204.services.clients.McpClientRegistry;

public class JobDispatcher {
    private static final Logger log = LoggerFactory.getLogger(JobDispatcher.class);
    private final AtomicInteger roundRobinCounter = new AtomicInteger(0);

    public JobDispatcher() {
    }

    public McpClient dispatchJob(Job job) {
        int index = Math.floorMod(roundRobinCounter.getAndIncrement(), McpClientRegistry.getInstance().size());
        log.info("Dispatching job " + job.id() + " to mcp client index: " + index);
        McpClient client = McpClientRegistry.getInstance().getClientByIndex(index);
        return client;
    }
}
