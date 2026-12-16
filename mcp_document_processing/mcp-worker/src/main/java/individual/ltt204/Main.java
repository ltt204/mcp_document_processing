package individual.ltt204;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.ScheduledThreadPoolExecutor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import individual.ltt204.Worker.WorkerBuilder;
import individual.ltt204.config.Config;
import individual.ltt204.config.ParsingToolConfig;
import individual.ltt204.config.StorageConfig;
import individual.ltt204.services.ParsingService;
import individual.ltt204.services.heartbeat.HeartbeatService;

public final class Main {
    private static final Logger log = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) throws IOException, InterruptedException {
        ParsingToolConfig.registerParsingTools();

        int port = Integer.parseInt(Config.getDotenv().get("WORKER_CONTAINER_PORT", "50051")); // This only works inside
                                                                                               // the docker container.

        HeartbeatService heartbeatService = HeartbeatService.newBuilder()
                .setWorkerId(Config.getDotenv().get("WORKER_ID", "worker-1"))
                .setTimeToLive(Integer.parseInt(Config.getDotenv().get("WORKER_HEARTBEAT_INTERVAL_SECONDS", "3")))
                .setWorkerAddress(Config.getDotenv().get("WORKER_ADDRESS", "localhost:50051")) // This is for telling
                                                                                               // the client which is
                                                                                               // the right public
                                                                                               // address to connect to
                                                                                               // the worker. Different
                                                                                               // from the docker
                                                                                               // internal port.
                .setHeartbeatRepository(StorageConfig.getHeartbeatRepository())
                .setSchedulerExecutor(new ScheduledThreadPoolExecutor(1))
                .build();

        ParsingService parsingService = ParsingService.newBuilder()
                .setFutureRepository(StorageConfig.getFutureRepository())
                .setIdempotencyRepository(StorageConfig.getIdempotencyRepository())
                .setPool(Config.getJobExecutorWithoutWaitingQueue(1, 1))
                .setHeartbeatService(heartbeatService)
                .build();

        Worker worker = new WorkerBuilder()
                .setPort(port)
                .services(List.of(parsingService.bindService()))
                .build();

        heartbeatService.start();
        try {
            worker.start();
            log.info("Worker server started on port " + port);
            worker.stop();
        } finally {
            heartbeatService.stop();
        }
    }
}
