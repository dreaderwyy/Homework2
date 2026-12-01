package dataservice.cache;

import dataservice.api.DataService;
import dataservice.support.RecordingDataService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class CachingDataServiceDecoratorTest {
    private final RecordingDataService delegate = new RecordingDataService();

    @Test
    void firstFindFillsCacheAndSecondFindDoesNotCallDelegate() {
        delegate.storage.saveData("key", "first");
        DataService service = new CachingDataServiceDecorator(delegate, CachePolicies.presentResultsOnly());
        assertEquals(Optional.of("first"), service.findDataByKey("key"));
        delegate.storage.saveData("key", "changed directly");
        assertEquals(Optional.of("first"), service.findDataByKey("key"));
        assertEquals(1, delegate.findCalls);
    }

    @Test
    void allResultsCachesEmptyResult() {
        DataService service = new CachingDataServiceDecorator(delegate, CachePolicies.allResults());
        assertEquals(Optional.empty(), service.findDataByKey("missing"));
        assertEquals(Optional.empty(), service.findDataByKey("missing"));
        assertEquals(1, delegate.findCalls);
    }

    @Test
    void presentResultsOnlyDoesNotCacheEmptyResult() {
        DataService service = new CachingDataServiceDecorator(delegate, CachePolicies.presentResultsOnly());
        assertEquals(Optional.empty(), service.findDataByKey("missing"));
        assertEquals(Optional.empty(), service.findDataByKey("missing"));
        assertEquals(2, delegate.findCalls);
    }

    @Test
    void customStrategyReceivesExactKeyAndResultOnlyOnMiss() {
        Optional<String> result = Optional.of("value");
        DataService fixed = new DataService() {
            @Override public Optional<String> findDataByKey(String key) { return result; }
            @Override public void saveData(String key, String data) { }
            @Override public boolean deleteData(String key) { return false; }
        };
        List<String> keys = new ArrayList<>();
        List<Optional<String>> results = new ArrayList<>();
        CachePolicy policy = (key, value) -> {
            keys.add(key);
            results.add(value);
            return true;
        };
        DataService service = new CachingDataServiceDecorator(fixed, policy);
        assertSame(result, service.findDataByKey("key"));
        assertSame(result, service.findDataByKey("key"));
        assertEquals(List.of("key"), keys);
        assertEquals(1, results.size());
        assertSame(result, results.get(0));
    }

    @Test
    void strategyCanDeclinePresentResults() {
        delegate.storage.saveData("key", "data");
        DataService service = new CachingDataServiceDecorator(delegate, (key, result) -> false);
        assertEquals(Optional.of("data"), service.findDataByKey("key"));
        assertEquals(Optional.of("data"), service.findDataByKey("key"));
        assertEquals(2, delegate.findCalls);
    }

    @Test
    void saveUpdatesStorageAndPreviouslyCachedValue() {
        delegate.storage.saveData("key", "old");
        DataService service = new CachingDataServiceDecorator(delegate, CachePolicies.allResults());
        assertEquals(Optional.of("old"), service.findDataByKey("key"));
        service.saveData("key", "new");
        assertEquals(Optional.of("new"), service.findDataByKey("key"));
        assertEquals(Optional.of("new"), delegate.storage.findDataByKey("key"));
        assertEquals(1, delegate.findCalls);
        assertEquals(1, delegate.saveCalls);
    }

    @Test
    void saveFillsCacheEvenWhenStrategyDeclinesResults() {
        DataService service = new CachingDataServiceDecorator(delegate, (key, result) -> false);
        service.saveData("key", "value");
        assertEquals(Optional.of("value"), service.findDataByKey("key"));
        assertEquals(0, delegate.findCalls);
    }

    @Test
    void saveReplacesNegativeCache() {
        DataService service = new CachingDataServiceDecorator(delegate, CachePolicies.allResults());
        assertEquals(Optional.empty(), service.findDataByKey("key"));
        service.saveData("key", "new");
        assertEquals(Optional.of("new"), service.findDataByKey("key"));
        assertEquals(1, delegate.findCalls);
    }

    @Test
    void successfulDeleteInvalidatesCache() {
        DataService service = new CachingDataServiceDecorator(delegate, CachePolicies.allResults());
        service.saveData("key", "data");
        assertTrue(service.deleteData("key"));
        assertEquals(Optional.empty(), service.findDataByKey("key"));
        assertEquals(1, delegate.findCalls);
        assertEquals(1, delegate.deleteCalls);
    }

    @Test
    void deleteReturningFalseAlsoInvalidatesCachedPresentResult() {
        delegate.storage.saveData("key", "old");
        DataService service = new CachingDataServiceDecorator(delegate, CachePolicies.allResults());
        assertEquals(Optional.of("old"), service.findDataByKey("key"));
        delegate.storage.deleteData("key");
        assertFalse(service.deleteData("key"));
        assertEquals(Optional.empty(), service.findDataByKey("key"));
        assertEquals(2, delegate.findCalls);
    }

    @Test
    void deleteReturningFalseInvalidatesNegativeCache() {
        DataService service = new CachingDataServiceDecorator(delegate, CachePolicies.allResults());
        assertEquals(Optional.empty(), service.findDataByKey("key"));
        assertFalse(service.deleteData("key"));
        delegate.storage.saveData("key", "new");
        assertEquals(Optional.of("new"), service.findDataByKey("key"));
        assertEquals(2, delegate.findCalls);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void failedSavePreservesPreviousPresentOrEmptyCache(boolean present) {
        if (present) {
            delegate.storage.saveData("key", "old");
        }
        DataService service = new CachingDataServiceDecorator(delegate, CachePolicies.allResults());
        Optional<String> before = service.findDataByKey("key");
        RuntimeException failure = new IllegalStateException("save failed");
        delegate.saveFailure = failure;
        assertSame(failure, assertThrows(IllegalStateException.class, () -> service.saveData("key", "new")));
        assertEquals(before, service.findDataByKey("key"));
        assertEquals(before, delegate.storage.findDataByKey("key"));
        assertEquals(1, delegate.findCalls);
        assertEquals(1, delegate.saveCalls);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void failedDeletePreservesPreviousPresentOrEmptyCache(boolean present) {
        if (present) {
            delegate.storage.saveData("key", "old");
        }
        DataService service = new CachingDataServiceDecorator(delegate, CachePolicies.allResults());
        Optional<String> before = service.findDataByKey("key");
        RuntimeException failure = new IllegalStateException("delete failed");
        delegate.deleteFailure = failure;
        assertSame(failure, assertThrows(IllegalStateException.class, () -> service.deleteData("key")));
        assertEquals(before, service.findDataByKey("key"));
        assertEquals(before, delegate.storage.findDataByKey("key"));
        assertEquals(1, delegate.findCalls);
        assertEquals(1, delegate.deleteCalls);
    }

    @Test
    void failedFindDoesNotFillCacheOrCallPolicy() {
        int[] policyCalls = {0};
        DataService service = new CachingDataServiceDecorator(delegate, (key, result) -> {
            policyCalls[0]++;
            return true;
        });
        RuntimeException failure = new IllegalStateException("find failed");
        delegate.findFailure = failure;
        assertSame(failure, assertThrows(IllegalStateException.class, () -> service.findDataByKey("key")));
        assertEquals(0, policyCalls[0]);
        delegate.findFailure = null;
        assertEquals(Optional.empty(), service.findDataByKey("key"));
        assertEquals(2, delegate.findCalls);
        assertEquals(1, policyCalls[0]);
    }

    @Test
    void nullOptionalFromDelegateIsRejectedBeforePolicy() {
        DataService broken = new DataService() {
            @Override public Optional<String> findDataByKey(String key) { return null; }
            @Override public void saveData(String key, String data) { }
            @Override public boolean deleteData(String key) { return false; }
        };
        List<String> policyCalls = new ArrayList<>();
        DataService service = new CachingDataServiceDecorator(broken, (key, result) -> {
            policyCalls.add(key);
            return true;
        });
        assertThrows(NullPointerException.class, () -> service.findDataByKey("key"));
        assertTrue(policyCalls.isEmpty());
    }

    @Test
    void differentKeysAndDifferentCachesAreIndependent() {
        delegate.storage.saveData("a", "A");
        delegate.storage.saveData("b", "B");
        DataService first = new CachingDataServiceDecorator(delegate, CachePolicies.allResults());
        DataService second = new CachingDataServiceDecorator(delegate, CachePolicies.allResults());
        assertEquals(Optional.of("A"), first.findDataByKey("a"));
        assertEquals(Optional.of("B"), first.findDataByKey("b"));
        delegate.storage.saveData("a", "new A");
        assertEquals(Optional.of("new A"), second.findDataByKey("a"));
        assertEquals(Optional.of("A"), first.findDataByKey("a"));
        assertEquals(3, delegate.findCalls);
    }
}
