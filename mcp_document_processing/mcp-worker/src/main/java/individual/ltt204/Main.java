package individual.ltt204;

import java.io.IOException;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import individual.ltt204.Worker.WorkerBuilder;
import individual.ltt204.config.Config;
import individual.ltt204.config.ParsingToolConfig;
import individual.ltt204.config.StorageConfig;
import individual.ltt204.services.ParsingService;

public final class Main {
    private static final Logger log = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) throws IOException, InterruptedException {
        ParsingToolConfig.registerParsingTools();

        int port = Integer.parseInt(Config.getDotenv().get("WORKER_CONTAINER_PORT", "50051"));
        ParsingService parsingService = new ParsingService.newBuilder()
                .setFutureRepository(StorageConfig.getFutureRepository())
                .setIdempotencyRepository(StorageConfig.getIdempotencyRepository())
                .setPool(Config.getJobExecutorWithoutWaitingQueue(1, 1))
                .build();

        Worker worker = new WorkerBuilder()
                .setPort(port)
                .services(List.of(parsingService.bindService()))
                .build();

        worker.start();
        log.info("Worker server started on port " + port);
        worker.stop();
    }
}
