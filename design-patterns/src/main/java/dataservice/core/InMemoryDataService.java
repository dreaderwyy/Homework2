package dataservice.core;

import dataservice.api.DataService;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class InMemoryDataService implements DataService {
    private final Map<String, String> data = new HashMap<>();

    @Override
    public Optional<String> findDataByKey(String key) {
        Objects.requireNonNull(key, "key must not be null");
        return Optional.ofNullable(data.get(key));
    }

    @Override
    public void saveData(String key, String value) {
        Objects.requireNonNull(key, "key must not be null");
        Objects.requireNonNull(value, "data must not be null");
        data.put(key, value);
    }

    @Override
    public boolean deleteData(String key) {
        Objects.requireNonNull(key, "key must not be null");
        return data.remove(key) != null;
    }
}
