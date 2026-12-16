package individual.ltt204.entities;

public class Heartbeat {
    private String workerId;
    private WorkerStatus status;
    private String workerAddress;
    private long timestamp;

    public Heartbeat(String workerId, WorkerStatus status, String workerAddress, long timestamp) {
        this.workerId = workerId;
        this.status = status;
        this.workerAddress = workerAddress;
        this.timestamp = timestamp;
    }

    public String getWorkerId() {
        return workerId;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public WorkerStatus getStatus() {
        return status;
    }

    public String getWorkerAddress() {
        return workerAddress;
    }
}
