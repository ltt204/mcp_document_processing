package individual.ltt204.utils;

import io.grpc.ConnectivityState;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;

import java.util.concurrent.TimeUnit;

public class ConnectionTester {
    public static boolean canConnect(String target, long timeoutSeconds) {
        System.out.println("Testing connection to: " + target + " with timeout: " + timeoutSeconds + " seconds");
        ManagedChannel channel = ManagedChannelBuilder.forTarget(target)
                .usePlaintext()
                .build();
        try {
            // true forces gRPC to initiate a connection immediately
            ConnectivityState state = channel.getState(true);
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds);

            while (state != ConnectivityState.READY) {
                if (state == ConnectivityState.TRANSIENT_FAILURE || state == ConnectivityState.SHUTDOWN) {
                    return false;
                }
                long remaining = deadline - System.nanoTime();
                if (remaining <= 0) {
                    return false; // Timed out
                }

                Thread.sleep(remaining / 1_000_000); // Sleep for the remaining time in milliseconds
                state = channel.getState(true);
            }
            return true;
        } catch (Exception e) {
            return false;
        } finally {
            channel.shutdownNow();
        }
    }
}
