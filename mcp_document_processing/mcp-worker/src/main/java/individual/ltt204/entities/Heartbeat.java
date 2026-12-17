package individual.ltt204.entities;

import individual.ltt204.enums.WorkerStatus;

public class Heartbeat {
    private String workerId;
    private WorkerStatus status;
    private String workerAddress;
    private long timestamp;

    public Heartbeat() {
    }

    public Heartbeat(String workerId, String workerAddress, WorkerStatus status, long timestamp) {
        this.workerId = workerId;
        this.workerAddress = workerAddress;
        this.status = status;
        this.timestamp = timestamp;
    }

    public String getWorkerId() {
        return workerId;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public String getWorkerAddress() {
        return workerAddress;
    }

    public void setWorkerId(String workerId) {
        this.workerId = workerId;
    }

    public void setWorkerAddress(String workerAddress) {
        this.workerAddress = workerAddress;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    public WorkerStatus getStatus() {
        return status;
    }

    public void setStatus(WorkerStatus status) {
        this.status = status;
    }
}
