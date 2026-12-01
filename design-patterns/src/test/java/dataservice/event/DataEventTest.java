package dataservice.event;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class DataEventTest {
    @Test
    void compactConstructorRejectsEveryNullComponent() {
        assertThrows(NullPointerException.class, () -> new DataEvent(null, "key", Optional.empty()));
        assertThrows(NullPointerException.class,
                () -> new DataEvent(DataOperation.SAVED, null, Optional.of("data")));
        assertThrows(NullPointerException.class, () -> new DataEvent(DataOperation.DELETED, "key", null));
    }

    @Test
    void recordKeepsValuesAndComparesByComponents() {
        DataEvent event = new DataEvent(DataOperation.SAVED, "key", Optional.of("data"));
        assertEquals(DataOperation.SAVED, event.operation());
        assertEquals("key", event.key());
        assertEquals(Optional.of("data"), event.value());
        assertEquals(new DataEvent(DataOperation.SAVED, "key", Optional.of("data")), event);
    }
}
