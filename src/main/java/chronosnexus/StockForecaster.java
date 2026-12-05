package chronosnexus;

import java.math.BigInteger;
import java.util.Optional;

public final class StockForecaster {
    private StockForecaster() {
    }

    /** Projects constant net daily flow, with overflow discarded and unmet consumption tracked. */
    public static Forecast forecast(ResourceInventory inventory, int horizonDays) {
        if (horizonDays < 0) {
            throw new IllegalArgumentException("Horizon must be nonnegative");
        }
        long dailyNet = inventory.dailyProduction() - inventory.dailyConsumption();
        BigInteger stock = BigInteger.valueOf(inventory.stock());
        BigInteger capacity = BigInteger.valueOf(inventory.storageCapacity());
        BigInteger projected = stock.add(BigInteger.valueOf(dailyNet).multiply(BigInteger.valueOf(horizonDays)));
        BigInteger unmet = projected.negate().max(BigInteger.ZERO);
        BigInteger overflow = projected.subtract(capacity).max(BigInteger.ZERO);
        long endingStock = projected.max(BigInteger.ZERO).min(capacity).longValueExact();
        long dispatchableStock = Math.min(inventory.stock(), endingStock);
        Optional<BigInteger> depletion = dailyNet < 0
                ? Optional.of(stock.multiply(BigInteger.valueOf(24)).divide(BigInteger.valueOf(-dailyNet)))
                : Optional.empty();
        return new Forecast(dailyNet, endingStock, dispatchableStock, unmet, overflow, depletion);
    }

    /** The depletion hour is relative to the snapshot, rounded down to a safe whole-hour deadline. */
    public record Forecast(long dailyNet, long endingStock, long dispatchableStock, BigInteger unmetDemand,
                           BigInteger overflow, Optional<BigInteger> depletionHour) {
    }
}
