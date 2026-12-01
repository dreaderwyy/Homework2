package dataservice.decorator;

import dataservice.api.DataService;

import java.util.Objects;
import java.util.Optional;

public final class ValidationDataServiceDecorator extends DataServiceDecorator {
    public ValidationDataServiceDecorator(DataService delegate) {
        super(delegate);
    }

    @Override
    public Optional<String> findDataByKey(String key) {
        validateKey(key);
        return super.findDataByKey(key);
    }

    @Override
    public void saveData(String key, String data) {
        validateKey(key);
        Objects.requireNonNull(data, "data must not be null");
        if (data.isBlank()) {
            throw new IllegalArgumentException("data must not be blank");
        }
        if (data.length() > 1000) {
            throw new IllegalArgumentException("data must contain at most 1000 characters");
        }
        super.saveData(key, data);
    }

    @Override
    public boolean deleteData(String key) {
        validateKey(key);
        return super.deleteData(key);
    }

    private void validateKey(String key) {
        Objects.requireNonNull(key, "key must not be null");
        if (key.isBlank()) {
            throw new IllegalArgumentException("key must not be blank");
        }
    }
}
