package individual.ltt204.services.clients;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

import individual.ltt204.config.WorkerConfig;
import individual.ltt204.entities.Heartbeat;

public class McpClientRegistry {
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

    public void registerClient(String name, McpClient client) {
        mcpClient.put(name, client);
    }

    public McpClient getClientByIndex(int index) {
        // This take O(n) time complexity. But since the number of clients is small, it
        // should be fine for now.
        return mcpClient.get(mcpClient.keySet().toArray()[index]);
    }

    public int size() {
        return mcpClient.size();
    }

    public void replaceAll(List<Heartbeat> heartbeats) {
        mcpClient.clear();
        for (Heartbeat heartbeat : heartbeats) {
            McpClient client = WorkerConfig.getClient(heartbeat.getWorkerAddress());
            mcpClient.put(heartbeat.getWorkerId(), client);
        }
    }
}
