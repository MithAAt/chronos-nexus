package chronosnexus;

import java.math.BigInteger;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import chronosnexus.MissionScheduler.ScheduledMission;
import chronosnexus.ResourceAllocator.Site;
import chronosnexus.ResourceAllocator.StockPoint;

/** Shared planning ledger. Actual inventory snapshots are immutable. */
final class StockReservations {
    private static final BigInteger HOURS_PER_DAY = BigInteger.valueOf(24);
    private final Map<InventoryKey, Ledger> ledgers = new HashMap<>();

    StockReservations(List<StockPoint> stocks, long startHour, int horizonDays) {
        for (StockPoint point : stocks) {
            point.resources().forEach((resource, inventory) -> ledgers.put(new InventoryKey(point.site(), resource),
                    new Ledger(inventory, startHour, StockForecaster.forecast(inventory, horizonDays))));
        }
    }

    boolean allows(Transfer transfer, ScheduledMission assignment) {
        long amount = assignment.mission().cargoAmount();
        Ledger origin = ledger(transfer.origin(), assignment);
        Ledger destination = ledger(transfer.destination(), assignment);
        return amount <= origin.forecast.dispatchableStock() - origin.withdrawn
                && origin.canBook(assignment.departureHour(), Movement.withdrawal(amount))
                && destination.canBook(assignment.arrivalHour(), Movement.receipt(amount));
    }

    void commit(Transfer transfer, ScheduledMission assignment) {
        long amount = assignment.mission().cargoAmount();
        Ledger origin = ledger(transfer.origin(), assignment);
        origin.events.merge(assignment.departureHour(), Movement.withdrawal(amount), Movement::add);
        origin.withdrawn += amount;
        Ledger destination = ledger(transfer.destination(), assignment);
        destination.events.merge(assignment.arrivalHour(), Movement.receipt(amount), Movement::add);
    }

    private Ledger ledger(Site site, ScheduledMission assignment) {
        return ledgers.get(new InventoryKey(site, assignment.mission().cargoType()));
    }

    record Transfer(Site origin, Site destination) {
    }

    private record InventoryKey(Site site, ResourceType resource) {
    }

    private record Movement(BigInteger withdrawals, BigInteger receipts) {
        private static Movement withdrawal(long amount) {
            return new Movement(scale(amount), BigInteger.ZERO);
        }

        private static Movement receipt(long amount) {
            return new Movement(BigInteger.ZERO, scale(amount));
        }

        private Movement add(Movement other) {
            return new Movement(withdrawals.add(other.withdrawals), receipts.add(other.receipts));
        }
    }

    private static BigInteger scale(long amount) {
        return BigInteger.valueOf(amount).multiply(HOURS_PER_DAY);
    }

    private static final class Ledger {
        private final ResourceInventory inventory;
        private final long startHour;
        private final StockForecaster.Forecast forecast;
        private final TreeMap<Long, Movement> events = new TreeMap<>();
        private long withdrawn;

        private Ledger(ResourceInventory inventory, long startHour, StockForecaster.Forecast forecast) {
            this.inventory = inventory;
            this.startHour = startHour;
            this.forecast = forecast;
        }

        private boolean canBook(long hour, Movement movement) {
            TreeMap<Long, Movement> tentative = new TreeMap<>(events);
            tentative.merge(hour, movement, Movement::add);
            BigInteger stock = scale(inventory.stock());
            BigInteger capacity = scale(inventory.storageCapacity());
            BigInteger rate = BigInteger.valueOf(forecast.dailyNet());
            long previous = startHour;
            for (var event : tentative.entrySet()) {
                long at = event.getKey();
                BigInteger change = rate.multiply(BigInteger.valueOf(at - previous));
                stock = stock.add(change).max(BigInteger.ZERO).min(capacity);
                stock = stock.subtract(event.getValue().withdrawals());
                if (stock.signum() < 0) {
                    return false;
                }
                stock = stock.add(event.getValue().receipts());
                if (stock.compareTo(capacity) > 0) {
                    return false;
                }
                previous = at;
            }
            return true;
        }
    }
}
