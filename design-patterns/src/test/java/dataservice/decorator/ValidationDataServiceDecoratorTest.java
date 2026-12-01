package dataservice.decorator;

import dataservice.support.RecordingDataService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ValidationDataServiceDecoratorTest {
    private final RecordingDataService delegate = new RecordingDataService();
    private final ValidationDataServiceDecorator service = new ValidationDataServiceDecorator(delegate);

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "   ", "\t\n", "\u2003"})
    void blankKeyIsRejectedInEveryMethodWithoutDelegation(String key) {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.findDataByKey(key));
        assertTrue(error.getMessage().contains("key"));
        assertThrows(IllegalArgumentException.class, () -> service.saveData(key, "data"));
        assertThrows(IllegalArgumentException.class, () -> service.deleteData(key));
        assertEquals(0, delegate.totalCalls());
    }

    @Test
    void nullKeysAreRejectedInEveryMethodWithoutDelegation() {
        assertThrows(NullPointerException.class, () -> service.findDataByKey(null));
        assertThrows(NullPointerException.class, () -> service.saveData(null, "data"));
        assertThrows(NullPointerException.class, () -> service.deleteData(null));
        assertEquals(0, delegate.totalCalls());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "   ", "\t\n", "\u2003"})
    void blankValueIsRejectedWithoutDelegation(String value) {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.saveData("key", value));
        assertTrue(error.getMessage().contains("data"));
        assertEquals(0, delegate.totalCalls());
    }

    @Test
    void nullValueIsRejectedWithoutDelegation() {
        assertThrows(NullPointerException.class, () -> service.saveData("key", null));
        assertEquals(0, delegate.totalCalls());
    }

    @Test
    void valueOf1000CharactersIsStoredUnchanged() {
        String value = "a".repeat(1000);
        service.saveData("key", value);
        assertEquals(Optional.of(value), service.findDataByKey("key"));
        assertTrue(service.deleteData("key"));
        assertEquals(1, delegate.saveCalls);
        assertEquals(1, delegate.findCalls);
        assertEquals(1, delegate.deleteCalls);
    }

    @Test
    void valueOf1001CharactersIsRejectedWithoutDelegation() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.saveData("key", "a".repeat(1001)));
        assertTrue(error.getMessage().contains("1000"));
        assertEquals(0, delegate.totalCalls());
    }

    @Test
    void validStringsAreNotTrimmed() {
        service.saveData(" key ", " data ");
        assertEquals(Optional.of(" data "), delegate.storage.findDataByKey(" key "));
        assertEquals(Optional.empty(), delegate.storage.findDataByKey("key"));
    }
}
