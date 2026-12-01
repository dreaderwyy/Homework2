package dataservice.decorator;

import dataservice.api.DataService;

import java.util.Objects;
import java.util.Optional;

public abstract class DataServiceDecorator implements DataService {
    protected final DataService delegate;

    protected DataServiceDecorator(DataService delegate) {
        this.delegate = Objects.requireNonNull(delegate, "delegate must not be null");
    }

    @Override
    public Optional<String> findDataByKey(String key) {
        return Objects.requireNonNull(delegate.findDataByKey(key), "delegate returned null Optional");
    }

    @Override
    public void saveData(String key, String data) {
        delegate.saveData(key, data);
    }

    @Override
    public boolean deleteData(String key) {
        return delegate.deleteData(key);
    }
}
