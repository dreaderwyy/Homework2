package dataservice.decorator;

import dataservice.support.FakeNanoTime;
import dataservice.support.RecordingDataService;
import dataservice.support.RecordingMetricSink;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class MetricsDataServiceDecoratorTest {
    private final RecordingDataService delegate = new RecordingDataService();
    private final FakeNanoTime clock = new FakeNanoTime();
    private final RecordingMetricSink metrics = new RecordingMetricSink();
    private final MetricsDataServiceDecorator service = new MetricsDataServiceDecorator(delegate, clock, metrics);

    @Test
    void successfulCallsPreserveResultsAndRecordExactDurations() {
        service.saveData("key", "data");
        assertEquals(Optional.of("data"), service.findDataByKey("key"));
        assertTrue(service.deleteData("key"));
        assertFalse(service.deleteData("key"));
        assertEquals(Optional.empty(), service.findDataByKey("key"));
        assertEquals(List.of("save", "find", "delete", "delete", "find"), metrics.operations);
        assertEquals(List.of(25L, 25L, 25L, 25L, 25L), metrics.durations);
        assertEquals(10, clock.calls);
        assertEquals(5, delegate.totalCalls());
    }

    @ParameterizedTest
    @ValueSource(strings = {"find", "save", "delete"})
    void failureStillRecordsOneMetricAndPreservesOriginalException(String operation) {
        RuntimeException failure = new IllegalStateException("delegate failed");
        delegate.findFailure = failure;
        delegate.saveFailure = failure;
        delegate.deleteFailure = failure;
        RuntimeException thrown = assertThrows(IllegalStateException.class, () -> {
            switch (operation) {
                case "find" -> service.findDataByKey("key");
                case "save" -> service.saveData("key", "data");
                case "delete" -> service.deleteData("key");
                default -> throw new AssertionError(operation);
            }
        });
        assertSame(failure, thrown);
        assertEquals(List.of(operation), metrics.operations);
        assertEquals(List.of(25L), metrics.durations);
        assertEquals(2, clock.calls);
        assertEquals(1, delegate.totalCalls());
    }

    @Test
    void equalTimeMarksProduceZeroDuration() {
        MetricsDataServiceDecorator sameTimeService = new MetricsDataServiceDecorator(delegate, () -> 100L, metrics);
        assertEquals(Optional.empty(), sameTimeService.findDataByKey("key"));
        assertEquals(List.of("find"), metrics.operations);
        assertEquals(List.of(0L), metrics.durations);
    }
}
