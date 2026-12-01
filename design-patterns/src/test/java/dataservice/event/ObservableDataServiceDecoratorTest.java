package dataservice.event;

import dataservice.support.RecordingDataService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ObservableDataServiceDecoratorTest {
    private final RecordingDataService delegate = new RecordingDataService();
    private final ObservableDataServiceDecorator service = new ObservableDataServiceDecorator(delegate);
    private final List<DataEvent> events = new ArrayList<>();

    @Test
    void subscriptionRejectsDuplicateAndUnsubscriptionStopsNotifications() {
        DataServiceListener listener = events::add;
        assertTrue(service.addListener(listener));
        assertFalse(service.addListener(listener));
        service.saveData("key", "first");
        assertEquals(List.of(new DataEvent(DataOperation.SAVED, "key", Optional.of("first"))), events);
        assertTrue(service.removeListener(listener));
        assertFalse(service.removeListener(listener));
        service.saveData("key", "second");
        assertEquals(1, events.size());
        assertEquals(Optional.of("second"), delegate.storage.findDataByKey("key"));
    }

    @Test
    void nullListenersAreRejectedOnAddAndRemove() {
        assertThrows(NullPointerException.class, () -> service.addListener(null));
        assertThrows(NullPointerException.class, () -> service.removeListener(null));
    }

    @Test
    void savedAndDeletedEventsHaveCorrectFieldsAndFindDoesNotPublish() {
        service.addListener(events::add);
        assertEquals(Optional.empty(), service.findDataByKey("key"));
        assertFalse(service.deleteData("key"));
        assertTrue(events.isEmpty());
        service.saveData("key", "first");
        service.saveData("key", "second");
        assertEquals(Optional.of("second"), service.findDataByKey("key"));
        assertTrue(service.deleteData("key"));
        assertFalse(service.deleteData("key"));
        assertEquals(List.of(
                new DataEvent(DataOperation.SAVED, "key", Optional.of("first")),
                new DataEvent(DataOperation.SAVED, "key", Optional.of("second")),
                new DataEvent(DataOperation.DELETED, "key", Optional.empty())), events);
        assertEquals(2, delegate.findCalls);
        assertEquals(2, delegate.saveCalls);
        assertEquals(3, delegate.deleteCalls);
    }

    @Test
    void notificationsFollowRegistrationOrder() {
        List<String> calls = new ArrayList<>();
        service.addListener(event -> calls.add("first:" + event.operation()));
        service.addListener(event -> calls.add("second:" + event.operation()));
        service.saveData("key", "data");
        service.deleteData("key");
        assertEquals(List.of("first:SAVED", "second:SAVED", "first:DELETED", "second:DELETED"), calls);
    }

    @Test
    void callbackSubscriptionChangesApplyOnlyToNextEvent() {
        List<String> calls = new ArrayList<>();
        DataServiceListener second = event -> calls.add("second");
        DataServiceListener third = event -> calls.add("third");
        service.addListener(event -> {
            calls.add("first");
            service.removeListener(second);
            service.addListener(third);
        });
        service.addListener(second);
        service.saveData("key", "one");
        assertEquals(List.of("first", "second"), calls);
        service.saveData("key", "two");
        assertEquals(List.of("first", "second", "first", "third"), calls);
    }

    @Test
    void listenerMayUnsubscribeItselfDuringCallback() {
        DataServiceListener listener = new DataServiceListener() {
            @Override
            public void onDataChanged(DataEvent event) {
                events.add(event);
                service.removeListener(this);
            }
        };
        service.addListener(listener);
        service.saveData("key", "one");
        service.saveData("key", "two");
        assertEquals(List.of(new DataEvent(DataOperation.SAVED, "key", Optional.of("one"))), events);
    }

    @ParameterizedTest
    @ValueSource(strings = {"find", "save", "delete"})
    void failedDelegateCallPublishesNothingAndPreservesException(String operation) {
        service.addListener(events::add);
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
        assertTrue(events.isEmpty());
        assertEquals(1, delegate.totalCalls());
    }

    @Test
    void listenerFailureReachesCallerAfterDataHasBeenSaved() {
        RuntimeException failure = new IllegalStateException("listener failed");
        service.addListener(event -> { throw failure; });
        service.addListener(events::add);
        assertSame(failure, assertThrows(IllegalStateException.class, () -> service.saveData("key", "data")));
        assertEquals(Optional.of("data"), delegate.storage.findDataByKey("key"));
        assertTrue(events.isEmpty());
    }

    @Test
    void listenerSeesAlreadySavedData() {
        List<Optional<String>> values = new ArrayList<>();
        service.addListener(event -> values.add(delegate.storage.findDataByKey(event.key())));
        service.saveData("key", "data");
        service.deleteData("key");
        assertEquals(List.of(Optional.of("data"), Optional.empty()), values);
    }
}
