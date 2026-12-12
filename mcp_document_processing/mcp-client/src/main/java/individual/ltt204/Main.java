package individual.ltt204;

import java.util.List;

import individual.ltt204.config.Config;
import individual.ltt204.config.ParsingToolConfig;
import individual.ltt204.config.StorageConfig;
import individual.ltt204.config.WorkerConfig;
import individual.ltt204.services.job.JobService;
import individual.ltt204.services.job.JobService.newBuilder;
import individual.ltt204.tools.JobTools;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpSyncServer;

/**
 * Hello world!
 */
public final class Main {

    public static McpSyncServer createMcpSyncServerSession() {
        ParsingToolConfig.registerParsingTools();
        WorkerConfig.registerMcpClients();

        JobService jobService = new newBuilder()
                .jobStorageService(StorageConfig.getJobStorageService())
                .futureStorageService(StorageConfig.getFutureActiveStorageService())
                .pool(Config.getJobExecutor(2, 2, 4))
                .mcpClient(WorkerConfig.getClient())
                .expotentialBackoff(Config.getExpotentialBackoff(3, 1000, 2, true))
                .dispatcher(WorkerConfig.getJobDispatcher())
                .build();

        JobTools jobTools = new JobTools(jobService, StorageConfig.getCallEntryStorageService());

        McpSyncServer syncServer = McpServer.sync(Config.getStdioServerTransportProvider())
                .serverInfo("mcp_document_processing", "1.0.0")
                .capabilities(Config.getServerCapabilities())
                .tools(List.of(jobTools.getSubmitToolJob(), jobTools.getStatusToolJob(),
                        jobTools.getResultToolJob(), jobTools.cancelToolJob()))
                .build();

        return syncServer;
    }

    public static void main(String[] args) {
        createMcpSyncServerSession();
    }
}
