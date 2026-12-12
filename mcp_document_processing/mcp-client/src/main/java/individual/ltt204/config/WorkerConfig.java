package individual.ltt204.config;

import java.util.Arrays;
import java.util.List;

import individual.ltt204.services.clients.McpClient;
import individual.ltt204.services.clients.McpClientRegistry;
import individual.ltt204.services.job.JobDispatcher;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;

public class WorkerConfig {
    public static List<String> getWorkerAddresses() {
        String addresses = Config.getDotenv().get("WORKER_ADDRESSES", "localhost:50051,localhost:50052");
        if (addresses.isEmpty()) {
            throw new IllegalArgumentException("WORKER_ADDRESSES environment variable is not set or empty.");
        }
        return Arrays.asList(addresses.split(","));
    }

    @Deprecated
    public static ManagedChannel getManagedChannel() {
        String target = "localhost:50051";

        ManagedChannel channel = ManagedChannelBuilder.forTarget(target)
                .usePlaintext()
                .maxInboundMessageSize(10 * 1024 * 1024) // Set max message's size to 10 MB
                .build();

        return channel;
    }

    @Deprecated
    public static McpClient getClient() {
        ManagedChannel channel = getManagedChannel();
        return new McpClient(channel);
    }

    public static McpClient getClient(String target) {
        return new McpClient(
                ManagedChannelBuilder.forTarget(target)
                        .usePlaintext()
                        .maxInboundMessageSize(10 * 1024 * 1024)
                        .build());
    }

    public static JobDispatcher getJobDispatcher() {
        return new JobDispatcher();
    }

    public static void registerMcpClients() {
        McpClientRegistry registry = McpClientRegistry.getInstance();

        List<String> workerAddresses = getWorkerAddresses();
        for (String address : workerAddresses) {
            McpClient client = getClient(address);
            registry.registerClient(address, client);
        }
    }
}
