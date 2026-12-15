package individual.ltt204.services.job;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

import org.jetbrains.annotations.TestOnly;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import individual.ltt204.entities.Job;
import individual.ltt204.entities.JobStatus;
import individual.ltt204.errors.job.WorkerErrorCode;
import individual.ltt204.grpc.ParsingRequest;
import individual.ltt204.repository.KeyValueStore;
import individual.ltt204.retry.ExponentialBackoff;
import individual.ltt204.services.clients.McpClient;
import individual.ltt204.tools.ToolRegistry;
import io.grpc.StatusRuntimeException;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;

/**
 * JobService
 * This class provides services for managing jobs, including submitting,
 * retrieving, and deleting jobs, as well as checking their status and results.
 */
public class JobService {
    private static final Logger log = LoggerFactory.getLogger(JobService.class);

    private final Predicate<Job> isJobInFinalState = job -> JobStatus.FINAL_STATES.contains(job.status());

    private KeyValueStore<String, Job> jobStorageService;
    private KeyValueStore<String, Future<?>> futureStorageService;
    private ThreadPoolExecutor pool;
    private JobDispatcher jobDispatcher;
    private ExponentialBackoff expotentialBackoff;
    private final Object futureLifecycleLock = new Object();

    private JobService(Builder builder) {
        this.jobStorageService = builder.jobStorageService;
        this.futureStorageService = builder.futureStorageService;
        this.pool = builder.pool;
        this.jobDispatcher = builder.jobDispatcher;
        this.expotentialBackoff = builder.expotentialBackoff;
    }

    public static Builder newBuilder() {
        return new Builder();
    }

    public static class Builder {
        private KeyValueStore<String, Job> jobStorageService;
        private KeyValueStore<String, Future<?>> futureStorageService;
        private ThreadPoolExecutor pool;
        private JobDispatcher jobDispatcher;
        private ExponentialBackoff expotentialBackoff;

        public Builder jobStorageService(KeyValueStore<String, Job> jobStorageService) {
            this.jobStorageService = jobStorageService;
            return this;
        }

        public Builder futureStorageService(KeyValueStore<String, Future<?>> futureStorageService) {
            this.futureStorageService = futureStorageService;
            return this;
        }

        public Builder pool(ThreadPoolExecutor pool) {
            this.pool = pool;
            return this;
        }

        public Builder expotentialBackoff(ExponentialBackoff expotentialBackoff) {
            this.expotentialBackoff = expotentialBackoff;
            return this;
        }

        public Builder dispatcher(JobDispatcher jobDispatcher) {
            this.jobDispatcher = jobDispatcher;
            return this;
        }

        public JobService build() {
            return new JobService(this);
        }
    }

    public void submitJob(String jobID, String filePath) throws RejectedExecutionException, RuntimeException {
        Job job = new Job(
                UUID.fromString(jobID),
                Map.of("filePath", filePath.trim()),
                null,
                JobStatus.PENDING,
                "Job for file: " + filePath,
                "Processing file: " + filePath);

        log.info("Submitting job " + job.id() + " for file: " + filePath);
        jobStorageService.putIfAbsent(job.id().toString(), job);
        synchronized (futureLifecycleLock) {
            try {
                Future<?> queuedJob = pool.submit(new JobProcessingRunner(job));
                futureStorageService.putIfAbsent(job.id().toString(), queuedJob);
            } catch (RejectedExecutionException e) {
                jobStorageService.remove(job.id().toString());
                futureStorageService.remove(job.id().toString());

                log.error("Rejected execution for job " + job.id() + ";\n Current numbers of active futures: "
                        + futureStorageService.size());

                throw new IllegalStateException("Server busy, retry later");
            }
        }

    }

    @TestOnly
    public String submitJob(String filePath) throws IllegalStateException, RuntimeException {
        Job job = new Job(
                UUID.randomUUID(),
                Map.of("filePath", filePath.trim()),
                null,
                JobStatus.PENDING,
                "Job for file: " + filePath,
                "Processing file: " + filePath);

        jobStorageService.putIfAbsent(job.id().toString(), job);
        synchronized (futureLifecycleLock) {
            try {
                Future<?> queuedJob = pool.submit(new JobProcessingRunner(job));
                futureStorageService.putIfAbsent(job.id().toString(), queuedJob);

            } catch (RejectedExecutionException e) {
                log.error("Rejected execution for job " + job.id() + ";\n Current numbers of active futures: "
                        + futureStorageService.size());
                jobStorageService.remove(job.id().toString());
                futureStorageService.remove(job.id().toString());

                throw new IllegalStateException("Server busy, retry later");
            }
        }

        return job.id().toString();

    }

    @TestOnly
    public int getJobCount() {
        return jobStorageService.size();
    }

    public Job retrieveJob(String jobId) {
        return jobStorageService.get(jobId);
    }

    public CallToolResult getJobStatus(String jobId) {
        Job job = jobStorageService.get(jobId);
        if (job == null) {
            return CallToolResult.builder()
                    .isError(true)
                    .addTextContent("Job not found: " + jobId)
                    .build();
        }
        return CallToolResult.builder()
                .addTextContent(job.status().toString())
                .build();
    }

    public CallToolResult getJobResult(String jobId) {
        if (jobId == null || jobId.isEmpty()) {
            return CallToolResult.builder()
                    .isError(true)
                    .addTextContent("Job ID is null or empty")
                    .build();
        }

        Job job = jobStorageService.get(jobId);
        if (job == null) {
            return CallToolResult.builder()
                    .isError(true)
                    .addTextContent("Job not found: " + jobId)
                    .build();
        }

        if (JobStatus.ERROR_STATES.contains(job.status())) {
            return CallToolResult.builder()
                    .isError(true)
                    .addTextContent("Failed to complete job: " + job.result().get(job.status().getLabel()))
                    .build();
        }

        if (JobStatus.NON_FINAL_STATES.contains(job.status())) {
            return CallToolResult.builder()
                    .addTextContent("Job is not completed yet. Current status: " + job.status())
                    .addTextContent("Job ID: " + jobId)
                    .build();
        }

        String content = job.result().get(job.status().getLabel()).toString();
        CallToolResult result = CallToolResult.builder()
                .addTextContent(content)
                .addTextContent("Job ID: " + jobId)
                .build();

        return result;
    }

    public CallToolResult cancelJob(String jobId) {
        Job job = jobStorageService.get(jobId);
        if (job == null) {
            return CallToolResult.builder()
                    .isError(true)
                    .addTextContent("Job not found: " + jobId)
                    .build();
        }

        if (job.status() == JobStatus.COMPLETED || job.status() == JobStatus.ERROR
                || job.status() == JobStatus.CANCELLED || job.status() == JobStatus.TIMEOUT) {
            return CallToolResult.builder()
                    .isError(true)
                    .addTextContent("Job is already in a final state: " + job.status())
                    .build();
        }

        Future<?> future = futureStorageService.get(jobId);
        if (future == null) {
            throw new IllegalArgumentException("Future not found for job: " + jobId);
        }
        log.info("Cancelling job " + jobId);
        boolean cancelled = future.cancel(true);
        log.info("Job " + jobId + " cancellation requested: " + cancelled);
        futureStorageService.remove(jobId);
        pool.purge();

        boolean updated = jobStorageService.computeIfPresent(
                job.id().toString(),
                job.WithResult(Map.of(JobStatus.CANCELLED.getLabel(), "Job is cancelled!"))
                        .WithStatus(JobStatus.CANCELLED),
                isJobInFinalState);

        var toolResult = CallToolResult.builder();

        // Handle the case where the job was cancelled but the status update failed
        if (cancelled && !updated) {
            // Check if the job status is already CANCELLED
            if (jobStorageService.get(jobId).status() != JobStatus.CANCELLED) {
                // Job status is not CANCELLED, but failed to update
                toolResult.isError(true)
                        .addTextContent("Failed to update job status to CANCELLED for job: " + jobId);
            } else {
                // Already CANCELLED
                toolResult.addTextContent("Job status is already CANCELLED for job: " + jobId);
            }

            return toolResult.build();
        }

        boolean success = cancelled && updated;
        return toolResult
                .isError(!success)
                .addTextContent(success ? "Job cancelled successfully." : "Failed to cancel job: " + jobId)
                .build();
    }

    private class JobProcessingRunner implements Runnable {
        private final Job job;

        public JobProcessingRunner(Job job) {
            this.job = job;
        }

        @Override
        public void run() {
            try {
                processJob(job);
            } finally {
                synchronized (futureLifecycleLock) {
                    futureStorageService.remove(job.id().toString());
                }
            }
        }
    }

    /**
     * Processes a job by executing the appropriate parser tool based on the file
     * extension.
     * Updates the job status and result in the job storage service.
     * In-process worker using ThreadPoolExecutor to handle job processing
     * asynchronously.
     *
     * @param job The job to be processed.
     */
    private void processJob(Job job) {
        // Set job status to inprogress
        try {

            jobStorageService.computeIfPresent(
                    job.id().toString(),
                    job.WithStatus(JobStatus.IN_PROGRESS),
                    isJobInFinalState);

            if (Thread.currentThread().isInterrupted()) {
                throw new InterruptedException("Job processing was interrupted");
            }

            String filePath = job.request().get("filePath").toString();
            ParsingRequest request = ParsingRequest.newBuilder()
                    .setJobId(job.id().toString())
                    .setFilepath(filePath)
                    .build();

            // Execute the job with exponential backoff to handle transient errors.
            // At every retry, the job will be dispatched to the next worker and the result
            // will be processed.
            expotentialBackoff.execute(() -> {
                McpClient client = jobDispatcher.dispatchJob(job);
                String result = client.convert(request,
                        ToolRegistry.getInstance().getToolTimeout(filePath),
                        TimeUnit.MILLISECONDS);

                jobStorageService.computeIfPresent(
                        job.id().toString(),
                        job.WithResult(Map.of(JobStatus.COMPLETED.getLabel(), result))
                                .WithStatus(JobStatus.COMPLETED),
                        isJobInFinalState);
            });

        } catch (IllegalArgumentException e) {
            log.error("Error processing job " + job.id() + ": " + e.getMessage());

            jobStorageService.computeIfPresent(
                    job.id().toString(),
                    job.WithResult(Map.of(JobStatus.ERROR.getLabel(), e.getMessage()))
                            .WithStatus(JobStatus.ERROR),
                    isJobInFinalState);

        } catch (InterruptedException e) {
            log.error("Job processing was interrupted for job " + job.id() + ": " + e.getMessage());
            Thread.currentThread().interrupt(); // Restore interrupted status

            jobStorageService.computeIfPresent(
                    job.id().toString(),
                    job.WithResult(Map.of(JobStatus.CANCELLED.getLabel(), "Job was interrupted"))
                            .WithStatus(JobStatus.CANCELLED),
                    isJobInFinalState);

        } catch (StatusRuntimeException e) {
            log.error("WORKERERROR for job " + job.id() + ": " + e.getMessage());

            jobStorageService.computeIfPresent(
                    job.id().toString(),
                    job.WithResult(
                            Map.of(WorkerErrorCode.getJobStatus(e.getStatus().getCode()).getLabel(),
                                    WorkerErrorCode.getMessage(e.getStatus().getCode())))
                            .WithStatus(WorkerErrorCode.getJobStatus(e.getStatus().getCode())),
                    isJobInFinalState);

        } catch (RuntimeException e) {
            log.error("No workers available!");

            jobStorageService.computeIfPresent(
                    job.id().toString(),
                    job.WithStatus(JobStatus.ERROR)
                            .WithResult(Map.of(JobStatus.ERROR.getLabel(), "Server is not available!")),
                    isJobInFinalState);
        }
    }
}
