package individual.ltt204.services;

import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.atomic.AtomicBoolean;

import individual.ltt204.entities.Job;
import individual.ltt204.grpc.ParsingRequest;
import individual.ltt204.grpc.ParsingResult;
import individual.ltt204.grpc.ParsingServiceGrpc;
import individual.ltt204.services.storage.IStorageService;
import individual.ltt204.tools.ParserTool;
import individual.ltt204.tools.ToolRegistry;
import io.grpc.Status;
import io.grpc.stub.ServerCallStreamObserver;
import io.grpc.stub.StreamObserver;

public class ParsingService extends ParsingServiceGrpc.ParsingServiceImplBase {
    private IStorageService<Future<?>> futureStorageService;
    private ThreadPoolExecutor pool;
    private final Object futureStorageLock = new Object();
    private AtomicBoolean isCancelled = new AtomicBoolean(false);

    private ParsingService(newBuilder builder) {
        this.futureStorageService = builder.futureStorageService;
        this.pool = builder.pool;
    }

    public static class newBuilder {
        // private IStorageService<Job> jobStorageService;
        private IStorageService<Future<?>> futureStorageService;
        private ThreadPoolExecutor pool;

        public newBuilder setJobStorageService(IStorageService<Job> jobStorageService) {
            // this.jobStorageService = jobStorageService;
            return this;
        }

        public newBuilder setFutureStorageService(IStorageService<Future<?>> futureStorageService) {
            this.futureStorageService = futureStorageService;
            return this;
        }

        public newBuilder setPool(ThreadPoolExecutor pool) {
            this.pool = pool;
            return this;
        }

        public ParsingService build() {
            return new ParsingService(this);
        }
    }

    private class ParsingJobRunner implements Runnable {
        private ParsingRequest request;
        private StreamObserver<ParsingResult> responseObserver;

        public ParsingJobRunner(ParsingRequest request, StreamObserver<ParsingResult> responseObserver) {
            this.request = request;
            this.responseObserver = responseObserver;
        }

        @Override
        public void run() {
            try {
                System.out.println("Thread " + Thread.currentThread().getName() + " is processing job "
                        + request.getJobId() + " for file: " + request.getFilepath() + "\n\n");

                String result = processJob(request.getFilepath());

                if (!isCancelled.get()) {
                    responseObserver.onNext(
                            ParsingResult.newBuilder()
                                    .setContent(result)
                                    .build());

                    System.out.println("Thread " + Thread.currentThread().getName() + " has completed job "
                            + request.getJobId() + " for file: " + request.getFilepath() + "\n\n");
                    responseObserver.onCompleted();
                }
            } catch (IllegalArgumentException e) {
                System.err.println("Invalid argument for job " + request.getJobId() + ":\n" + e.getMessage());
                Thread.currentThread().interrupt();

                responseObserver.onError(
                        Status.INVALID_ARGUMENT
                                .withDescription("Invalid argument: " + e.getMessage())
                                .withCause(e)
                                .asRuntimeException());
            } catch (RuntimeException e) {
                System.err.println("Error parsing the document for job " + request.getJobId() + ":\n" + e.getMessage());
                Thread.currentThread().interrupt();

                responseObserver.onError(
                        Status.INTERNAL
                                .withDescription("Error parsing the document: " + e.getMessage())
                                .withCause(e)
                                .asRuntimeException());
            } catch (InterruptedException e) {
                System.err.println("Interrupted while parsing the document for job " + request.getJobId() + ":\n"
                        + e.getMessage());
                Thread.currentThread().interrupt();

                if (isCancelled.get()) {
                    responseObserver.onError(
                            Status.CANCELLED
                                    .withDescription("Job was cancelled: " + e.getMessage())
                                    .withCause(e)
                                    .asRuntimeException());
                }
            } finally {
                synchronized (futureStorageLock) {
                    futureStorageService.delete(request.getJobId());
                }
            }
        }

        private String processJob(String filePath)
                throws RuntimeException, IllegalArgumentException, InterruptedException {
            if (Thread.currentThread().isInterrupted()) {
                System.err.println("Throw InterruptedException for " + filePath);
                throw new InterruptedException("Job is cancelled");
            }

            ParserTool parserTool = ToolRegistry.getInstance()
                    .getToolByFileExtension(filePath);

            return parserTool.execute(filePath);
        }
    }

    @Override
    public void convert(ParsingRequest request,
            StreamObserver<ParsingResult> responseObserver) {
        try {
            ServerCallStreamObserver<ParsingResult> serverCallStreamObserver = (ServerCallStreamObserver<ParsingResult>) responseObserver;
            serverCallStreamObserver.setOnCancelHandler(() -> {
                System.out.println("Client cancelled the request for job " + request.getJobId());
                Future<?> future = futureStorageService.retrieve(request.getJobId());
                isCancelled.set(true);
                if (future != null) {
                    future.cancel(true);
                }
            });

            synchronized (futureStorageLock) {
                try {
                    Future<?> submittedJob = pool.submit(new ParsingJobRunner(request, responseObserver));
                    isCancelled.set(false);
                    futureStorageService.store(request.getJobId(), submittedJob);
                } catch (RejectedExecutionException e) {
                    System.err.println("Job " + request.getJobId() + " was rejected: " + e.getMessage());
                    responseObserver.onError(
                            Status.RESOURCE_EXHAUSTED
                                    .withDescription("Job was rejected: " + e.getMessage())
                                    .withCause(e)
                                    .asRuntimeException());
                }
            }

        } catch (IllegalArgumentException e) {
            System.err.println("Error parsing the document for job " + request.getJobId() + ": " + e.getMessage());
            responseObserver.onError(
                    Status.INVALID_ARGUMENT
                            .withDescription(
                                    "Error parsing the document for job " + request.getJobId() + ": " + e.getMessage())
                            .withCause(e)
                            .asRuntimeException());
            e.printStackTrace();
        }
    }
}
