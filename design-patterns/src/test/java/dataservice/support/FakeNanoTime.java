package dataservice.support;

import java.util.function.LongSupplier;

public final class FakeNanoTime implements LongSupplier {
    public int calls;

    @Override
    public long getAsLong() {
        // Каждая следующая отметка на 25 нс больше предыдущей.
        return 100L + 25L * calls++;
    }
}
