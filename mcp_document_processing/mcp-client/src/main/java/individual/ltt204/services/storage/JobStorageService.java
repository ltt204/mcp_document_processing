package individual.ltt204.services.storage;

import individual.ltt204.entities.Job;
import individual.ltt204.entities.JobStatus;
import individual.ltt204.services.storage.methods.KeyValueStore;

/**
 * JobStorageService
 * Storing Job Results in a thread-safe manner using a KeyValueStore
 * implementation.
 */
public class JobStorageService implements IStorageService<Job> {

    private KeyValueStore<String, Job> jobStorage;

    public JobStorageService(KeyValueStore<String, Job> keyValueStore) {
        this.jobStorage = keyValueStore;
    }

    @Override
    public boolean checkAndUpdate(String key, Job value) {
        boolean isSaved = jobStorage.computeIfPresent(key, value, (v) -> JobStatus.FINAL_STATES.contains(v.status()));

        return isSaved;
    }

    @Override
    public Job retrieve(String key) {
        return jobStorage.get(key);
    }

    @Override
    public void delete(String key) {
        jobStorage.remove(key);
    }

    @Override
    public int getCount() {
        return jobStorage.size();
    }

    @Override
    public Job store(String key, Job value) {
        return jobStorage.putIfAbsent(key, value) ? value : null;
    }
}
