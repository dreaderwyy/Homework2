package dataservice.support;

import dataservice.api.DataService;
import dataservice.core.InMemoryDataService;

import java.util.Optional;

/** Простой test double: настоящее хранилище, счётчики и управляемые ошибки. */
public final class RecordingDataService implements DataService {
    public final DataService storage = new InMemoryDataService();
    public int findCalls;
    public int saveCalls;
    public int deleteCalls;
    public RuntimeException findFailure;
    public RuntimeException saveFailure;
    public RuntimeException deleteFailure;

    @Override
    public Optional<String> findDataByKey(String key) {
        findCalls++;
        if (findFailure != null) {
            throw findFailure;
        }
        return storage.findDataByKey(key);
    }

    @Override
    public void saveData(String key, String data) {
        saveCalls++;
        if (saveFailure != null) {
            throw saveFailure;
        }
        storage.saveData(key, data);
    }

    @Override
    public boolean deleteData(String key) {
        deleteCalls++;
        if (deleteFailure != null) {
            throw deleteFailure;
        }
        return storage.deleteData(key);
    }

    public int totalCalls() {
        return findCalls + saveCalls + deleteCalls;
    }
}
