package individual.ltt204.services.storage;

import java.util.concurrent.Future;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import individual.ltt204.repository.IRepository;
import individual.ltt204.services.storage.methods.KeyValueStore;

public class ActiveFutureStorageService implements IRepository<Future<?>> {
    private static final Logger log = LoggerFactory.getLogger(ActiveFutureStorageService.class);
    private KeyValueStore<String, Future<?>> futureStorage;

    public ActiveFutureStorageService(KeyValueStore<String, Future<?>> futureStorage) {
        this.futureStorage = futureStorage;
    }

    @Override
    public Future<?> store(String key, Future<?> value) {
        boolean success = futureStorage.putIfAbsent(key, value);
        log.info("Size of futureStorage after storing: " + futureStorage.size());

        return success ? value : null;
    }

    @Override
    public boolean checkAndUpdate(String key, Future<?> value) {
        futureStorage.computeIfPresent(key, value);
        return true;
    }

    @Override
    public Future<?> retrieve(String key) {
        return futureStorage.get(key);
    }

    @Override
    public void delete(String key) {
        futureStorage.remove(key);
        log.info("Size of futureStorage after deleting: " + futureStorage.size());
    }

    @Override
    public int getCount() {
        return futureStorage.size();
    }

}
