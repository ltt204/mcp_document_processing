package individual.ltt204.repository.abstraction;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

public class ConcurrentHashMapRepository<K, V> implements IRepository<K, V> {
    private final ConcurrentHashMap<K, V> map;

    public ConcurrentHashMapRepository() {
        this.map = new ConcurrentHashMap<>();
    }

    @Override
    public boolean compute(K key, V value) {
        try {
            return map.compute(key, (k, v) -> value) != null;
        } catch (NullPointerException e) {
            return false;
        }
    }

    @Override
    public boolean computeIfPresent(K key, V value, Predicate<V> skipIf) {
        try {
            return map.compute(key, (currentKey, existingValue) -> {
                if (existingValue == null) {
                    return null;
                }

                if (skipIf.test(existingValue)) {
                    return existingValue;
                }

                return value;
            }) != null;
        } catch (NullPointerException e) {
            return false;
        }
    }

    @Override
    public boolean computeIfPresent(K key, V value) {
        try {
            return map.computeIfPresent(key, (k, v) -> value) != null;
        } catch (NullPointerException e) {
            return false;
        }
    }

    @Override
    public V get(K key) {
        return map.get(key);
    }

    @Override
    public boolean putIfAbsent(K key, V value) {
        try {
            return map.putIfAbsent(key, value) == null;
        } catch (NullPointerException e) {
            return false;
        }
    }

    @Override
    public void remove(K key) {
        map.remove(key);
    }

    @Override
    public int size() {
        return map.size();
    }

    @Override
    public List<V> scan() {
        // TODO Auto-generated method stub
        throw new UnsupportedOperationException("Unimplemented method 'scan'");
    }
}