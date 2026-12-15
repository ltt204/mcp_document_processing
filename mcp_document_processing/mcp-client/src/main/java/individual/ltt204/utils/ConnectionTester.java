package individual.ltt204.utils;

import io.grpc.ConnectivityState;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;

import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ConnectionTester {
    private final static Logger log = LoggerFactory.getLogger(ConnectionTester.class);

    public static boolean canConnect(String target, long timeout, TimeUnit unit) {
        log.info("Testing connection to: " + target + " with timeout: " + timeout + " " + unit);
        ManagedChannel channel = ManagedChannelBuilder.forTarget(target)
                .usePlaintext()
                .build();
        try {
            // true forces gRPC to initiate a connection immediately
            ConnectivityState state = channel.getState(true);
            long deadline = System.nanoTime() + unit.toNanos(timeout);

            while (state != ConnectivityState.READY) {
                if (state == ConnectivityState.TRANSIENT_FAILURE || state == ConnectivityState.SHUTDOWN) {
                    return false;
                }
                long remaining = deadline - System.nanoTime();
                if (remaining <= 0) {
                    return false; // Timed out
                }

                Thread.sleep(TimeUnit.NANOSECONDS.toMillis(remaining));
                state = channel.getState(true);
            }

            log.info("Successfully connected to: " + target);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } catch (Exception e) {
            return false;
        } finally {
            channel.shutdownNow();
        }
    }
}
