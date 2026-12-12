package individual.ltt204.services.clients;

import java.util.concurrent.ConcurrentHashMap;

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
}
