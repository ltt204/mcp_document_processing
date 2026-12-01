package individual.ltt204.errors.job;

import java.util.List;

import individual.ltt204.entities.JobStatus;

public enum WorkerErrorCode {
    INTERNAL("Internal error occurred in worker service:"),
    DEADLINE_EXCEEDED("Job processing timed out. Please try again."),
    UNAVAILABLE("Worker service is unavailable."),
    ABORTED("Job processing was aborted due to an error."),
    CANCELLED("Job processing was cancelled."),
    RESOURCE_EXHAUSTED("Worker service resource exhausted."),
    INVALID_ARGUMENT("Invalid argument provided to worker service."),
    ALREADY_EXISTS("Resource already exists in worker service."),
    UNKNOWN("Unknown error occurred in worker service."),
    NOT_FOUND("Resource not found in worker service."),
    UNIMPLEMENTED("Worker service method not implemented."),
    ;

    private final String message;

    WorkerErrorCode(String message) {
        this.message = message;
    }

    public String getMessage() {
        return message;
    }

    public JobStatus getJobStatus() {
        switch (this) {
            case INTERNAL:
            case UNAVAILABLE:
            case ABORTED:
            case RESOURCE_EXHAUSTED:
                return JobStatus.ERROR;
            case CANCELLED:
                return JobStatus.CANCELLED;
            case DEADLINE_EXCEEDED:
                return JobStatus.TIMEOUT;
            default:
                return JobStatus.ERROR;
        }
    }

    public static List<WorkerErrorCode> getRetryableStatuses() {
        return List.of(
                WorkerErrorCode.INTERNAL,
                WorkerErrorCode.UNAVAILABLE,
                WorkerErrorCode.ABORTED,
                WorkerErrorCode.RESOURCE_EXHAUSTED);
    }

    public static JobStatus getJobStatus(io.grpc.Status.Code errorCode) {
        return WorkerErrorCode.valueOf(errorCode.name()).getJobStatus();
    }

    public static String getMessage(io.grpc.Status.Code errorCode) {
        return WorkerErrorCode.valueOf(errorCode.name()).getMessage();
    }
}
