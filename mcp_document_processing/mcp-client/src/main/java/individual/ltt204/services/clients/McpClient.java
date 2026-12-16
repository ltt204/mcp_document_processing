package individual.ltt204.services.clients;

import java.util.concurrent.TimeUnit;

import individual.ltt204.entities.WorkerStatus;
import individual.ltt204.grpc.ParsingRequest;
import individual.ltt204.grpc.ParsingResult;
import individual.ltt204.grpc.ParsingServiceGrpc;
import individual.ltt204.grpc.ParsingServiceGrpc.ParsingServiceBlockingStub;
import io.grpc.ManagedChannel;
import io.grpc.StatusRuntimeException;

public class McpClient {
    private final ParsingServiceBlockingStub blockingStub;
    private final String workerID;
    private final WorkerStatus workerStatus;

    public McpClient(ManagedChannel channel, String workerID, WorkerStatus workerStatus) {
        this.blockingStub = ParsingServiceGrpc.newBlockingStub(channel);
        this.workerID = workerID;
        this.workerStatus = workerStatus;
    }

    /**
     * Converts a document by sending a ParsingRequest to the gRPC server.
     *
     * @param request  The ParsingRequest containing the file path to be processed.
     * @param duration The maximum time to wait for the response.
     * @param timeUnit The time unit of the duration parameter.
     * @return The content of the ParsingResult if successful, or null if an error
     *         occurred.
     */
    public String convert(ParsingRequest request, long duration, TimeUnit timeUnit) throws StatusRuntimeException {
        ParsingResult response = blockingStub
                .withDeadlineAfter(duration, timeUnit)
                .convert(request);

        return response.getContent();
    }

    public String getWorkerID() {
        return workerID;
    }

    public WorkerStatus getWorkerStatus() {
        return workerStatus;
    }
}