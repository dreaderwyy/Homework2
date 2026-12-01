package dataservice;

import dataservice.api.DataService;
import dataservice.cache.CachePolicies;
import dataservice.cache.CachingDataServiceDecorator;
import dataservice.decorator.LoggingDataServiceDecorator;
import dataservice.decorator.MetricsDataServiceDecorator;
import dataservice.decorator.ValidationDataServiceDecorator;
import dataservice.event.DataEvent;
import dataservice.event.DataOperation;
import dataservice.event.ObservableDataServiceDecorator;
import dataservice.support.FakeNanoTime;
import dataservice.support.RecordingDataService;
import dataservice.support.RecordingMetricSink;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class DataServiceIntegrationTest {
    private final RecordingDataService storage = new RecordingDataService();
    private final List<String> logs = new ArrayList<>();
    private final List<DataEvent> events = new ArrayList<>();
    private final RecordingMetricSink metrics = new RecordingMetricSink();
    private final FakeNanoTime clock = new FakeNanoTime();
    private final ObservableDataServiceDecorator observable = new ObservableDataServiceDecorator(
            new CachingDataServiceDecorator(storage, CachePolicies.presentResultsOnly()));
    private final DataService service = new ValidationDataServiceDecorator(
            new LoggingDataServiceDecorator(
                    new MetricsDataServiceDecorator(observable, clock, metrics), logs::add));

    DataServiceIntegrationTest() {
        observable.addListener(events::add);
    }

    @Test
    void validSaveProducesOneLogOneMetricAndOneEvent() {
        service.saveData("key", "data");
        assertEquals(Optional.of("data"), storage.storage.findDataByKey("key"));
        assertEquals(1, storage.saveCalls);
        assertEquals(List.of("save key=key"), logs);
        assertEquals(List.of("save"), metrics.operations);
        assertEquals(List.of(25L), metrics.durations);
        assertEquals(2, clock.calls);
        assertEquals(List.of(new DataEvent(DataOperation.SAVED, "key", Optional.of("data"))), events);
    }

    @ParameterizedTest
    @ValueSource(strings = {"find", "save", "delete"})
    void invalidKeyStopsWholeChainBeforeSideEffects(String operation) {
        assertThrows(IllegalArgumentException.class, () -> {
            switch (operation) {
                case "find" -> service.findDataByKey(" ");
                case "save" -> service.saveData(" ", "data");
                case "delete" -> service.deleteData(" ");
                default -> throw new AssertionError(operation);
            }
        });
        assertNoSideEffects();
    }

    @Test
    void invalidValuesAndNullsStopWholeChainBeforeSideEffects() {
        assertThrows(NullPointerException.class, () -> service.findDataByKey(null));
        assertThrows(NullPointerException.class, () -> service.saveData(null, "data"));
        assertThrows(NullPointerException.class, () -> service.deleteData(null));
        assertThrows(NullPointerException.class, () -> service.saveData("key", null));
        assertThrows(IllegalArgumentException.class, () -> service.saveData("key", ""));
        assertThrows(IllegalArgumentException.class, () -> service.saveData("key", "a".repeat(1001)));
        assertNoSideEffects();
    }

    @Test
    void successfulDeleteInvalidatesCachePublishesEventAndNextFindIsEmpty() {
        service.saveData("key", "data");
        assertEquals(Optional.of("data"), service.findDataByKey("key"));
        assertEquals(0, storage.findCalls);
        assertTrue(service.deleteData("key"));
        assertEquals(Optional.empty(), service.findDataByKey("key"));
        assertEquals(1, storage.findCalls);
        assertEquals(1, storage.deleteCalls);
        assertEquals(List.of(
                new DataEvent(DataOperation.SAVED, "key", Optional.of("data")),
                new DataEvent(DataOperation.DELETED, "key", Optional.empty())), events);
        assertEquals(List.of("save key=key", "find key=key found=true",
                "delete key=key deleted=true", "find key=key found=false"), logs);
        assertEquals(List.of("save", "find", "delete", "find"), metrics.operations);
        assertEquals(List.of(25L, 25L, 25L, 25L), metrics.durations);
    }

    @Test
    void cacheHitsAreStillLoggedAndMeasuredWithoutExtraEvents() {
        storage.storage.saveData("key", "data");
        assertEquals(Optional.of("data"), service.findDataByKey("key"));
        assertEquals(Optional.of("data"), service.findDataByKey("key"));
        assertEquals(1, storage.findCalls);
        assertEquals(List.of("find key=key found=true", "find key=key found=true"), logs);
        assertEquals(List.of("find", "find"), metrics.operations);
        assertEquals(List.of(25L, 25L), metrics.durations);
        assertTrue(events.isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"find", "save", "delete"})
    void storageFailureProducesOnlyMetricAndKeepsOriginalException(String operation) {
        RuntimeException failure = new IllegalStateException("storage failed");
        storage.findFailure = failure;
        storage.saveFailure = failure;
        storage.deleteFailure = failure;
        RuntimeException thrown = assertThrows(IllegalStateException.class, () -> {
            switch (operation) {
                case "find" -> service.findDataByKey("key");
                case "save" -> service.saveData("key", "data");
                case "delete" -> service.deleteData("key");
                default -> throw new AssertionError(operation);
            }
        });
        assertSame(failure, thrown);
        assertTrue(logs.isEmpty());
        assertTrue(events.isEmpty());
        assertEquals(List.of(operation), metrics.operations);
        assertEquals(List.of(25L), metrics.durations);
        assertEquals(1, storage.totalCalls());
    }

    @Test
    void listenerFailureDoesNotUndoWriteOrCacheUpdateAndStillProducesMetric() {
        RuntimeException failure = new IllegalStateException("listener failed");
        observable.addListener(event -> { throw failure; });
        assertSame(failure, assertThrows(IllegalStateException.class, () -> service.saveData("key", "data")));
        assertEquals(Optional.of("data"), storage.storage.findDataByKey("key"));
        assertEquals(List.of(new DataEvent(DataOperation.SAVED, "key", Optional.of("data"))), events);
        assertTrue(logs.isEmpty());
        assertEquals(List.of("save"), metrics.operations);
        assertEquals(Optional.of("data"), service.findDataByKey("key"));
        assertEquals(0, storage.findCalls);
    }

    private void assertNoSideEffects() {
        assertEquals(0, storage.totalCalls());
        assertTrue(logs.isEmpty());
        assertTrue(metrics.operations.isEmpty());
        assertTrue(events.isEmpty());
        assertEquals(0, clock.calls);
    }
}
