package individual.ltt204.services.clients;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import individual.ltt204.config.WorkerConfig;
import individual.ltt204.entities.Heartbeat;

public class McpClientRegistry {
    private static final Logger log = LoggerFactory.getLogger(McpClientRegistry.class);

    private static volatile McpClientRegistry instance;
    private static volatile ConcurrentHashMap<String, McpClient> mcpClient;

    McpClientRegistry() {
    }

    public static McpClientRegistry getInstance() {
        if (instance == null) {
            synchronized (McpClientRegistry.class) {
                if (instance == null) {
                    instance = new McpClientRegistry();
                    mcpClient = new ConcurrentHashMap<>();
                }
            }
        }
        return instance;
    }

    public synchronized void registerClient(String name, McpClient client) {
        McpClient previous = mcpClient.put(name, client);
        if (previous != null && previous != client) {
            previous.close();
        }
    }

    public McpClient getClientByIndex(int index) {
        // This take O(n) time complexity. But since the number of clients is small, it
        // should be fine for now.
        return mcpClient.get(mcpClient.keySet().toArray()[index]);
    }

    public int size() {
        return mcpClient.size();
    }

    public synchronized void replaceAll(List<Heartbeat> heartbeats) {
        Set<String> heartbeatWorkerIds = new HashSet<>();
        for (Heartbeat heartbeat : heartbeats) {
            String workerId = heartbeat.getWorkerId();
            heartbeatWorkerIds.add(workerId);

            McpClient current = mcpClient.get(workerId);
            if (current != null && heartbeat.getWorkerAddress().equals(current.getWorkerAddress())) {
                current.updateHeartbeat(heartbeat.getStatus(), heartbeat.getTimestamp());
                continue;
            }

            McpClient updated = WorkerConfig.getClient(heartbeat);
            if (updated == null) {
                log.warn("Unable to create a client for worker {} at {}", workerId,
                        heartbeat.getWorkerAddress());
                continue;
            }

            McpClient previous = mcpClient.put(workerId, updated);
            if (previous != null) {
                previous.close();
            }
        }

        mcpClient.forEach((workerId, client) -> {
            if (!heartbeatWorkerIds.contains(workerId) && mcpClient.remove(workerId, client)) {
                client.close();
                log.info("Removed worker {} from the client registry", workerId);
            }
        });

        log.info("Clients in the registry: {}", mcpClient.keySet());
    }
}
