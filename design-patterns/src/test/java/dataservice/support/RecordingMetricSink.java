package dataservice.support;

import dataservice.sink.MetricSink;

import java.util.ArrayList;
import java.util.List;

public final class RecordingMetricSink implements MetricSink {
    public final List<String> operations = new ArrayList<>();
    public final List<Long> durations = new ArrayList<>();

    @Override
    public void record(String operation, long elapsedNanos) {
        operations.add(operation);
        durations.add(elapsedNanos);
    }
}
