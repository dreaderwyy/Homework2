package dataservice;

import dataservice.api.DataService;
import dataservice.cache.CachePolicies;
import dataservice.cache.CachingDataServiceDecorator;
import dataservice.core.InMemoryDataService;
import dataservice.decorator.LoggingDataServiceDecorator;
import dataservice.decorator.MetricsDataServiceDecorator;
import dataservice.decorator.ValidationDataServiceDecorator;
import dataservice.event.ObservableDataServiceDecorator;
import dataservice.sink.LogSink;
import dataservice.sink.MetricSink;

public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        LogSink logSink = System.out::println;
        MetricSink metricSink = (operation, nanos) ->
                System.out.println("metric operation=" + operation + " elapsedNanos=" + nanos);

        DataService storage = new InMemoryDataService();
        DataService cached = new CachingDataServiceDecorator(storage, CachePolicies.presentResultsOnly());
        ObservableDataServiceDecorator observable = new ObservableDataServiceDecorator(cached);
        DataService service = new ValidationDataServiceDecorator(
                new LoggingDataServiceDecorator(
                        new MetricsDataServiceDecorator(observable, System::nanoTime, metricSink),
                        logSink));

        observable.addListener(event -> System.out.println("event=" + event));
        service.saveData("course", "Java");
        System.out.println("First find: " + service.findDataByKey("course"));
        System.out.println("Cached find: " + service.findDataByKey("course"));
        service.saveData("course", "Java 17");
        service.deleteData("course");
        System.out.println("After delete: " + service.findDataByKey("course"));
    }
}
