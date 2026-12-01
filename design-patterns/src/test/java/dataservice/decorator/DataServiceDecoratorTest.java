package dataservice.decorator;

import dataservice.api.DataService;
import dataservice.cache.CachePolicies;
import dataservice.cache.CachingDataServiceDecorator;
import dataservice.core.InMemoryDataService;
import dataservice.event.ObservableDataServiceDecorator;
import dataservice.support.RecordingDataService;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class DataServiceDecoratorTest {
    @Test
    void baseDecoratorDelegatesAllOperations() {
        RecordingDataService delegate = new RecordingDataService();
        DataService service = new DataServiceDecorator(delegate) { };
        service.saveData("key", "data");
        assertEquals(Optional.of("data"), service.findDataByKey("key"));
        assertTrue(service.deleteData("key"));
        assertEquals(1, delegate.findCalls);
        assertEquals(1, delegate.saveCalls);
        assertEquals(1, delegate.deleteCalls);
    }

    @Test
    void allDecoratorsRejectNullDelegate() {
        assertThrows(NullPointerException.class, () -> new DataServiceDecorator(null) { });
        assertThrows(NullPointerException.class, () -> new ValidationDataServiceDecorator(null));
        assertThrows(NullPointerException.class,
                () -> new CachingDataServiceDecorator(null, CachePolicies.allResults()));
        assertThrows(NullPointerException.class, () -> new LoggingDataServiceDecorator(null, m -> { }));
        assertThrows(NullPointerException.class,
                () -> new MetricsDataServiceDecorator(null, () -> 0L, (o, n) -> { }));
        assertThrows(NullPointerException.class, () -> new ObservableDataServiceDecorator(null));
    }

    @Test
    void constructorsRejectNullAdditionalDependencies() {
        DataService storage = new InMemoryDataService();
        assertThrows(NullPointerException.class, () -> new CachingDataServiceDecorator(storage, null));
        assertThrows(NullPointerException.class, () -> new LoggingDataServiceDecorator(storage, null));
        assertThrows(NullPointerException.class,
                () -> new MetricsDataServiceDecorator(storage, null, (o, n) -> { }));
        assertThrows(NullPointerException.class,
                () -> new MetricsDataServiceDecorator(storage, () -> 0L, null));
    }
}
