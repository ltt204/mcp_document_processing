package individual.ltt204.errors.job;

public class WorkerError {
    private enum WorkerErrorCode {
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
    }

    public static String getMessage(io.grpc.Status.Code errorCode) {
        return WorkerErrorCode.valueOf(errorCode.name()).getMessage();
    }
}
