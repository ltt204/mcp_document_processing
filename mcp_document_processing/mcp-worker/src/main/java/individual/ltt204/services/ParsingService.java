package individual.ltt204.services;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import individual.ltt204.entities.Job;
import individual.ltt204.entities.JobStatus;
import individual.ltt204.entities.WorkerStatus;
import individual.ltt204.grpc.ParsingRequest;
import individual.ltt204.grpc.ParsingResult;
import individual.ltt204.grpc.ParsingServiceGrpc;
import individual.ltt204.repositories.abstraction.IRepository;
import individual.ltt204.services.heartbeat.HeartbeatService;
import individual.ltt204.tools.ParserTool;
import individual.ltt204.tools.ToolRegistry;
import io.grpc.Status;
import io.grpc.stub.ServerCallStreamObserver;
import io.grpc.stub.StreamObserver;

public class ParsingService extends ParsingServiceGrpc.ParsingServiceImplBase {
    private final static Logger log = LoggerFactory.getLogger(ParsingService.class);

    private IRepository<String, Future<?>> futureRepository;
    private IRepository<String, Job> idempotencyRepository;
    private ThreadPoolExecutor pool;
    private HeartbeatService heartbeatService;
    private final Object futureStorageLock = new Object();

    private ParsingService(Builder builder) {
        this.futureRepository = builder.futureRepository;
        this.idempotencyRepository = builder.idempotencyRepository;
        this.pool = builder.pool;
        this.heartbeatService = builder.heartbeatService;
    }

    public static Builder newBuilder() {
        return new Builder();
    }

    public static class Builder {
        private IRepository<String, Future<?>> futureRepository;
        private IRepository<String, Job> idempotencyRepository;
        private ThreadPoolExecutor pool;
        private HeartbeatService heartbeatService;

        public Builder setFutureRepository(IRepository<String, Future<?>> futureRepository) {
            this.futureRepository = futureRepository;
            return this;
        }

        public Builder setIdempotencyRepository(IRepository<String, Job> idempotencyRepository) {
            this.idempotencyRepository = idempotencyRepository;
            return this;
        }

        public Builder setPool(ThreadPoolExecutor pool) {
            this.pool = pool;
            return this;
        }

        public Builder setHeartbeatService(HeartbeatService heartbeatService) {
            this.heartbeatService = heartbeatService;
            return this;
        }

        public ParsingService build() {
            if (futureRepository == null || idempotencyRepository == null || pool == null) {
                throw new IllegalStateException("Future repository, idempotency repository, and pool are required.");
            }
            return new ParsingService(this);
        }
    }

    private class ParsingJobRunner implements Runnable {
        private ParsingRequest request;
        private Job job;
        private StreamObserver<ParsingResult> responseObserver;

        public ParsingJobRunner(ParsingRequest request, Job job, StreamObserver<ParsingResult> responseObserver) {
            this.request = request;
            this.job = job;
            this.responseObserver = responseObserver;
        }

        private void updateJob(JobStatus status, Map<String, Object> result) {
            Job updatedJob = job.WithResult(result).WithStatus(status);
            if (!idempotencyRepository.computeIfPresent(job.id().toString(), updatedJob, null)) {
                log.warn("Could not update stored job {} to status {}", job.id(), status);
            }
        }

        @Override
        public void run() {
            try {
                log.info("Thread " + Thread.currentThread().getName() + " is processing job "
                        + request.getJobId() + " for file: " + request.getFilepath() + "\n\n");
                heartbeatService.setStatus(WorkerStatus.BUSY);

                String result = processJob(request.getFilepath());

                updateJob(JobStatus.COMPLETED, Map.of("content", result));

                responseObserver.onNext(
                        ParsingResult.newBuilder()
                                .setContent(result)
                                .build());

                log.info("Thread " + Thread.currentThread().getName() + " has completed job "
                        + request.getJobId() + " for file: " + request.getFilepath() + "\n\n");
                responseObserver.onCompleted();
            } catch (IllegalArgumentException e) {
                log.error("Invalid argument for job " + request.getJobId() + ":\n" + e.getMessage());
                String errorMessage = "Invalid argument for job " + request.getJobId() + ": " + e.getMessage();

                updateJob(JobStatus.ERROR, Map.of(JobStatus.ERROR.getLabel(), errorMessage));

                responseObserver.onError(
                        Status.INVALID_ARGUMENT
                                .withDescription(errorMessage)
                                .withCause(e)
                                .asRuntimeException());
            } catch (RuntimeException e) {
                log.error("Error parsing the document for job " + request.getJobId() + ":\n" + e.getMessage());
                String errorMessage = "Error parsing the document: " + String.valueOf(e.getMessage());
                updateJob(JobStatus.ERROR, Map.of(JobStatus.ERROR.getLabel(), errorMessage));

                responseObserver.onError(
                        Status.INTERNAL
                                .withDescription(errorMessage)
                                .withCause(e)
                                .asRuntimeException());
            } catch (InterruptedException e) {
                log.error("Interrupted while parsing the document for job " + request.getJobId() + ":\n"
                        + e.getMessage());
                Thread.currentThread().interrupt();
                String errorMessage = "Job was cancelled: " + String.valueOf(e.getMessage());
                updateJob(JobStatus.CANCELLED, Map.of(JobStatus.CANCELLED.getLabel(), errorMessage));

                responseObserver.onError(
                        Status.CANCELLED
                                .withDescription(errorMessage)
                                .withCause(e)
                                .asRuntimeException());
            } finally {
                synchronized (futureStorageLock) {
                    heartbeatService.setStatus(WorkerStatus.IDLE);
                    futureRepository.remove(request.getJobId());
                }
            }
        }

        private String processJob(String filePath)
                throws RuntimeException, IllegalArgumentException, InterruptedException {
            if (Thread.currentThread().isInterrupted()) {
                log.error("Throw InterruptedException for " + filePath);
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
                log.info("Client cancelled the request for job " + request.getJobId());
                Future<?> future = futureRepository.get(request.getJobId());
                if (future != null) {
                    future.cancel(true);
                }
            });

            String jobId = request.getJobId();
            Job job = new Job(
                    UUID.fromString(jobId),
                    Map.of("filepath", request.getFilepath()),
                    null,
                    JobStatus.PENDING,
                    "Parsing Job",
                    "Job to parse the document at " + request.getFilepath());

            boolean success = idempotencyRepository.putIfAbsent(jobId, job);

            if (!success) {
                log.warn("Job " + jobId + " is a duplicate");
                JobStatus existingStatus = idempotencyRepository.get(jobId).status();

                if (existingStatus == JobStatus.COMPLETED
                        && idempotencyRepository.get(jobId) != null
                        && idempotencyRepository.get(jobId).result() != null
                        && idempotencyRepository.get(jobId).result().get("content") != null) {
                    responseObserver.onNext(
                            ParsingResult.newBuilder()
                                    .setContent((String) idempotencyRepository.get(jobId).result().get("content"))
                                    .build());
                    responseObserver.onCompleted();
                    return;
                }

                responseObserver.onError(
                        Status.ALREADY_EXISTS
                                .withDescription("Job " + jobId + " is a duplicate. Current status: "
                                        + idempotencyRepository.get(jobId).status())
                                .asRuntimeException());
                return;
            }

            synchronized (futureStorageLock) {
                try {
                    Future<?> submittedJob = pool.submit(new ParsingJobRunner(request, job, responseObserver));
                    futureRepository.putIfAbsent(request.getJobId(), submittedJob);
                } catch (RejectedExecutionException e) {
                    log.error("Job " + request.getJobId() + " was rejected: " + e.getMessage());
                    String errorMessage = "Job was rejected: " + String.valueOf(e.getMessage());
                    Job rejectedJob = job.WithResult(Map.of(JobStatus.ERROR.getLabel(), errorMessage))
                            .WithStatus(JobStatus.ERROR);
                    idempotencyRepository.computeIfPresent(jobId, rejectedJob, null);
                    responseObserver.onError(
                            Status.RESOURCE_EXHAUSTED
                                    .withDescription(errorMessage)
                                    .withCause(e)
                                    .asRuntimeException());
                }
            }

        } catch (IllegalArgumentException e) {
            log.error("Error parsing the document for job " + request.getJobId() + ": " + e.getMessage());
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
