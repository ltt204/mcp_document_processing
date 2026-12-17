package individual.ltt204.repository.abstraction;

import java.util.HashSet;
import java.util.List;
import java.util.function.Predicate;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import individual.ltt204.config.Config;
import redis.clients.jedis.AbstractTransaction;
import redis.clients.jedis.RedisClient;
import redis.clients.jedis.Response;
import redis.clients.jedis.params.ScanParams;
import redis.clients.jedis.params.SetParams;
import redis.clients.jedis.resps.ScanResult;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

public class RedisRepository<K, V> implements IRepository<K, V> {
    protected static final Logger log = LoggerFactory.getLogger(RedisRepository.class);
    protected final RedisClient redisClient;
    protected final String keyPrefix;
    protected final ObjectMapper objectMapper = Config.getObjectMapper();
    protected final Class<V> valueType;
    protected final int maxRetries;
    protected final int expirationSeconds;

    public RedisRepository(RedisClient redisClient, String keyPrefix, Class<V> valueType, int maxRetries,
            int expirationSeconds) {
        if (maxRetries < 1) {
            throw new IllegalArgumentException("Invalid maxRetries or expirationSeconds. Both must be greater than 0.");
        }
        this.redisClient = redisClient;
        this.keyPrefix = keyPrefix;
        this.valueType = valueType;
        this.maxRetries = maxRetries;
        this.expirationSeconds = expirationSeconds;
    }

    @Override
    public boolean computeIfPresent(K key, V value, Predicate<V> skipIf) {
        for (int i = 0; i < maxRetries; i++) {
            try (AbstractTransaction atx = redisClient.transaction(false)) {
                String redisKey = keyPrefix + key.toString();
                atx.watch(redisKey);

                Response<String> currentValue = atx.get(redisKey);

                if (currentValue.get() == null) {
                    return false; // Key is not present, nothing to compute
                }
                V existingValue = objectMapper.readValue(currentValue.get(), valueType);

                if (skipIf.test(existingValue)) {
                    atx.unwatch();
                    return false; // Condition not satisfied, nothing to compute
                }

                String newValueJson = objectMapper.writeValueAsString(value);

                atx.multi();
                if (expirationSeconds > 0) {
                    atx.set(redisKey, newValueJson, SetParams.setParams().ex(expirationSeconds));
                } else {
                    atx.set(redisKey, newValueJson);
                }
                List<Object> result = atx.exec();

                if (result == null) {
                    // Transaction failed due to a watch condition, retry
                    continue;
                }

                return true;
            } catch (Exception e) {
                log.error("Error during computeIfPresent: " + e.getMessage());
                try {
                    Thread.sleep(100); // Sleep for 100 milliseconds before retrying
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt(); // Restore interrupted status
                    throw new RuntimeException("Thread interrupted during retry", ie);
                }
            }
        }
        // Failed to computeIfPresent after serveral retries
        throw new RuntimeException("Server is busy or unavailable.");
    }

    @Override
    public boolean computeIfPresent(K key, V value) {
        for (int i = 0; i < maxRetries; i++) {
            try (AbstractTransaction atx = redisClient.transaction(false)) {
                String redisKey = keyPrefix + key.toString();
                atx.watch(redisKey);

                Response<String> currentValue = atx.get(redisKey);

                if (currentValue.get() != null) {
                    String newValueJson = objectMapper.writeValueAsString(value);

                    atx.multi();
                    if (expirationSeconds > 0) {
                        atx.set(redisKey, newValueJson, SetParams.setParams().ex(expirationSeconds));
                    } else {
                        atx.set(redisKey, newValueJson);
                    }
                    List<Object> result = atx.exec();

                    if (result == null) {
                        // Transaction failed due to a watch condition, retry
                        continue;
                    }

                    return true;
                }

                return false;
            } catch (Exception e) {
                // Handle the exception (e.g., log it)
                log.error("Error during computeIfPresent: " + e.getMessage());
                // Optionally, you can add a small delay before retrying
                try {
                    Thread.sleep(100); // Sleep for 100 milliseconds before retrying
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt(); // Restore interrupted status
                    throw new RuntimeException("Thread interrupted during retry", ie);
                }
            }
        }

        // "Failed to computeIfPresent after serveral retries
        throw new RuntimeException("Server is busy or unavailable.");
    }

    @Override
    public boolean compute(K key, V value) {
        for (int i = 0; i < maxRetries; i++) {
            try (AbstractTransaction atx = redisClient.transaction(false)) {
                String redisKey = keyPrefix + key.toString();
                atx.watch(redisKey);

                String newValueJson = objectMapper.writeValueAsString(value);

                atx.multi();
                if (expirationSeconds > 0) {
                    atx.set(redisKey, newValueJson, SetParams.setParams().ex(expirationSeconds));
                } else {
                    atx.set(redisKey, newValueJson);
                }
                List<Object> result = atx.exec();

                if (result == null) {
                    // Transaction failed due to a watch condition, retry
                    continue;
                }

                return true;
            } catch (Exception e) {
                // Handle the exception (e.g., log it)
                log.error("Error during compute: " + e.getMessage());
                // Optionally, you can add a small delay before retrying
                try {
                    Thread.sleep(100); // Sleep for 100 milliseconds before retrying
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt(); // Restore interrupted status
                    throw new RuntimeException("Thread interrupted during retry", ie);
                }
            }
        }

        throw new RuntimeException("Failed to compute after " + maxRetries + " retries");
    }

    @Override
    public V get(K key) throws JacksonException {
        String redisKey = keyPrefix + key.toString();
        String valueJson = redisClient.get(redisKey);

        if (valueJson == null) {
            return null;
        }

        return objectMapper.readValue(valueJson, valueType);
    }

    @Override
    public boolean putIfAbsent(K key, V value) {
        String redisKey = keyPrefix + key.toString();

        String newValueJson = objectMapper.writeValueAsString(value);

        SetParams setParams = expirationSeconds > 0 ? SetParams.setParams().ex(expirationSeconds).nx()
                : SetParams.setParams().nx();

        return "OK".equals(redisClient.set(redisKey, newValueJson, setParams));
    }

    @Override
    public void remove(K key) {
        try {
            String redisKey = keyPrefix + key.toString();
            redisClient.del(redisKey);
        } catch (Exception e) {
            log.error("Error during remove operation: " + e.getMessage());
            throw new RuntimeException("Error during remove operation: " + e.getMessage(), e);
        }
    }

    @Override
    public int size() {
        try {
            HashSet<String> uniqueKeys = new HashSet<>();
            ScanResult<String> result = redisClient.scan(ScanParams.SCAN_POINTER_START,
                    new ScanParams().match(keyPrefix + "*").count(500));

            uniqueKeys.addAll(result.getResult());
            return uniqueKeys.size();
        } catch (Exception e) {
            log.error("Error during size operation: " + e.getMessage());
            throw new RuntimeException("Error during size operation: " + e.getMessage(), e);
        }
    }

    @Override
    public List<V> scan() {
        try {
            HashSet<V> values = new HashSet<>();
            String pattern = keyPrefix + "*";
            ScanResult<String> result = redisClient.scan(ScanParams.SCAN_POINTER_START,
                    new ScanParams().match(pattern).count(500));

            for (String key : result.getResult()) {
                String valueJson = redisClient.get(key);
                if (valueJson != null) {
                    V value = objectMapper.readValue(valueJson, valueType);
                    values.add(value);
                }
            }

            return List.copyOf(values);
        } catch (Exception e) {
            log.error("Error during scanByNamespace operation: " + e.getMessage());
            throw new RuntimeException("Error during scanByNamespace operation: " + e.getMessage(), e);
        }
    }
}
