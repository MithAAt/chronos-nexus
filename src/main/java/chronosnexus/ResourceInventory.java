package chronosnexus;

/** The stock, capacity, daily flow rates, and local importance of one resource. */
public record ResourceInventory(long stock, long storageCapacity, long dailyProduction,
                                long dailyConsumption, double importance) {
    public ResourceInventory {
        if (stock < 0 || storageCapacity < 0 || dailyProduction < 0 || dailyConsumption < 0) {
            throw new IllegalArgumentException("Stock, capacity, and daily rates must be nonnegative");
        }
        if (stock > storageCapacity) {
            throw new IllegalArgumentException("Stock must not exceed storage capacity");
        }
        if (!Double.isFinite(importance) || importance < 0 || importance > 1) {
            throw new IllegalArgumentException("Resource importance must be between 0 and 1");
        }
    }
}
