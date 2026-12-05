package chronosnexus;

import java.math.BigInteger;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StockForecasterTest {
    @Test
    void reproducesAcademicShortageExample() {
        var forecast = StockForecaster.forecast(new ResourceInventory(10_000, 20_000, 300, 700, 1), 30);

        assertEquals(-400, forecast.dailyNet());
        assertEquals(0, forecast.endingStock());
        assertEquals(0, forecast.dispatchableStock());
        assertEquals(BigInteger.valueOf(600), forecast.depletionHour().orElseThrow());
        assertEquals(BigInteger.valueOf(2_000), forecast.unmetDemand());
    }

    @Test
    void capsStorageAndDistinguishesOverflowFromDispatchableStock() {
        var forecast = StockForecaster.forecast(new ResourceInventory(5, 10, 8, 2, 0), 2);

        assertEquals(10, forecast.endingStock());
        assertEquals(5, forecast.dispatchableStock());
        assertEquals(BigInteger.valueOf(7), forecast.overflow());
        assertTrue(forecast.depletionHour().isEmpty());
    }

    @Test
    void preservesLocalDemandAndRoundsDownToAnArrivalHour() {
        var inventory = new ResourceInventory(4, 10, 0, 7, 1);
        var forecast = StockForecaster.forecast(inventory, 1);

        assertEquals(BigInteger.valueOf(13), forecast.depletionHour().orElseThrow());
        assertEquals(BigInteger.valueOf(3), forecast.unmetDemand());
        assertEquals(4, StockForecaster.forecast(inventory, 0).dispatchableStock());
        assertEquals(3, StockForecaster.forecast(new ResourceInventory(10, 10, 0, 7, 1), 1).dispatchableStock());
        assertThrows(IllegalArgumentException.class, () -> StockForecaster.forecast(inventory, -1));
    }

    @Test
    void calculatesUnmetQuantitiesBeyondLongRange() {
        var forecast = StockForecaster.forecast(new ResourceInventory(0, 1, 0, Long.MAX_VALUE, 1), 2);

        assertEquals(BigInteger.valueOf(Long.MAX_VALUE).multiply(BigInteger.TWO), forecast.unmetDemand());
        assertEquals(BigInteger.ZERO, forecast.depletionHour().orElseThrow());
    }
}
