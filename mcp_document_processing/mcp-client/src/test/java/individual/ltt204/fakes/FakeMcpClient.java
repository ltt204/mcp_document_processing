package individual.ltt204.fakes;

import java.util.concurrent.TimeUnit;

import individual.ltt204.grpc.ParsingRequest;
import individual.ltt204.services.clients.McpClient;
import io.grpc.ManagedChannel;
import io.grpc.StatusRuntimeException;

public class FakeMcpClient extends McpClient {
    public FakeMcpClient(ManagedChannel channel) {
        super(channel);
    }

    @Override
    public String convert(ParsingRequest request, long duration, TimeUnit timeUnit) throws StatusRuntimeException {
        return "Fake response for file: " + request.getFilepath();
    }
}
