package dataservice.cache;

public final class CachePolicies {
    private CachePolicies() {
    }

    /** Кэширует найденные значения и результаты отсутствия данных. */
    public static CachePolicy allResults() {
        return (key, result) -> true;
    }

    /** Кэширует только найденные значения. */
    public static CachePolicy presentResultsOnly() {
        return (key, result) -> result.isPresent();
    }
}
