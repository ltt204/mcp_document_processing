package individual.ltt204.entities;

import individual.ltt204.enums.WorkerStatus;

public class Heartbeat {
    private String workerId;
    private String workerAddress;
    private WorkerStatus status;
    private long timestamp;

    public Heartbeat() {
    }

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

    public void setWorkerId(String workerId) {
        this.workerId = workerId;
    }

    public void setWorkerAddress(String workerAddress) {
        this.workerAddress = workerAddress;
    }

    public void setStatus(WorkerStatus status) {
        this.status = status;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }
}