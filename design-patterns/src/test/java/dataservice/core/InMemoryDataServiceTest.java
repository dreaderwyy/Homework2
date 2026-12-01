package dataservice.core;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class InMemoryDataServiceTest {
    @Test
    void savesReplacesFindsAndDeletesData() {
        InMemoryDataService service = new InMemoryDataService();
        assertEquals(Optional.empty(), service.findDataByKey("key"));
        assertFalse(service.deleteData("key"));
        service.saveData("key", "first");
        assertEquals(Optional.of("first"), service.findDataByKey("key"));
        service.saveData("key", "second");
        assertEquals(Optional.of("second"), service.findDataByKey("key"));
        assertTrue(service.deleteData("key"));
        assertEquals(Optional.empty(), service.findDataByKey("key"));
        assertFalse(service.deleteData("key"));
    }

    @Test
    void rejectsNullKeysAndValues() {
        InMemoryDataService service = new InMemoryDataService();
        assertThrows(NullPointerException.class, () -> service.findDataByKey(null));
        assertThrows(NullPointerException.class, () -> service.saveData(null, "data"));
        assertThrows(NullPointerException.class, () -> service.saveData("key", null));
        assertThrows(NullPointerException.class, () -> service.deleteData(null));
        assertEquals(Optional.empty(), service.findDataByKey("key"));
    }

    @Test
    void allowsEmptyStringsWithoutBusinessValidation() {
        InMemoryDataService service = new InMemoryDataService();
        service.saveData("", "");
        assertEquals(Optional.of(""), service.findDataByKey(""));
        assertTrue(service.deleteData(""));
    }

    @Test
    void instancesHaveIndependentStorage() {
        InMemoryDataService first = new InMemoryDataService();
        InMemoryDataService second = new InMemoryDataService();
        first.saveData("key", "data");
        assertEquals(Optional.empty(), second.findDataByKey("key"));
    }
}
