package individual.ltt204.entities;

public class Heartbeat {
    private String workerId;
    private WorkerStatus status;
    private long timestamp;

    public Heartbeat(String workerId, WorkerStatus status, long timestamp) {
        this.workerId = workerId;
        this.status = status;
        this.timestamp = timestamp;
    }

    public String getWorkerId() {
        return workerId;
    }

    public long getTimestamp() {
        return timestamp;
    }
}
