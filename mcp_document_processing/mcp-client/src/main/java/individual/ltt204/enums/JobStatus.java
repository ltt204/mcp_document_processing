package individual.ltt204.entities;

import java.util.HashSet;
import java.util.Set;

public enum JobStatus {
    PENDING("pending"),
    IN_PROGRESS("in_progress"),
    COMPLETED("result"),
    ERROR("error"),
    CANCELLED("cancelled"),
    TIMEOUT("timeout");

    public static Set<JobStatus> FINAL_STATES = new HashSet<>();
    static {
        FINAL_STATES.add(JobStatus.COMPLETED);
        FINAL_STATES.add(JobStatus.ERROR);
        FINAL_STATES.add(JobStatus.CANCELLED);
        FINAL_STATES.add(JobStatus.TIMEOUT);
    }

    public static Set<JobStatus> NON_FINAL_STATES = new HashSet<>();
    static {
        NON_FINAL_STATES.add(JobStatus.PENDING);
        NON_FINAL_STATES.add(JobStatus.IN_PROGRESS);
    }

    public static Set<JobStatus> ERROR_STATES = new HashSet<>();
    static {
        ERROR_STATES.add(JobStatus.ERROR);
        ERROR_STATES.add(JobStatus.CANCELLED);
        ERROR_STATES.add(JobStatus.TIMEOUT);
    }

    private final String label;

    JobStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
