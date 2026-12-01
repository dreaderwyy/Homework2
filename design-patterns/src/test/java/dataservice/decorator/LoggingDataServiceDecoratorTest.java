package dataservice.decorator;

import dataservice.support.RecordingDataService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class LoggingDataServiceDecoratorTest {
    private final RecordingDataService delegate = new RecordingDataService();
    private final List<String> logs = new ArrayList<>();
    private final LoggingDataServiceDecorator service = new LoggingDataServiceDecorator(delegate, logs::add);

    @Test
    void logsExactlyOneMessagePerSuccessfulCallWithActualResult() {
        assertEquals(Optional.empty(), service.findDataByKey("key"));
        service.saveData("key", "data");
        assertEquals(Optional.of("data"), service.findDataByKey("key"));
        assertTrue(service.deleteData("key"));
        assertFalse(service.deleteData("key"));
        assertEquals(List.of(
                "find key=key found=false",
                "save key=key",
                "find key=key found=true",
                "delete key=key deleted=true",
                "delete key=key deleted=false"), logs);
        assertEquals(2, delegate.findCalls);
        assertEquals(1, delegate.saveCalls);
        assertEquals(2, delegate.deleteCalls);
    }

    @ParameterizedTest
    @ValueSource(strings = {"find", "save", "delete"})
    void failedDelegateCallIsNotLoggedAndSameExceptionReachesCaller(String operation) {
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
        assertTrue(logs.isEmpty());
        assertEquals(1, delegate.totalCalls());
    }
}
