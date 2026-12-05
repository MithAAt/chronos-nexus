package chronosnexus;

import java.util.Objects;

public record Spacecraft(String id, Planet location, long maximumCargoCapacity, double maximumFuelCapacity,
                         double currentFuel, double speed, double reliability, double operatingCostPerHour,
                         long availableFromHour, boolean operational) {
    public Spacecraft {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(location, "location");
        if (id.isBlank() || maximumCargoCapacity < 0 || availableFromHour < 0) {
            throw new IllegalArgumentException("Spacecraft ID must be nonblank and cargo capacity and hour nonnegative");
        }
        if (!Double.isFinite(maximumFuelCapacity) || !Double.isFinite(currentFuel)
                || currentFuel < 0 || currentFuel > maximumFuelCapacity) {
            throw new IllegalArgumentException("Fuel must be finite and satisfy 0 <= current <= maximum");
        }
        if (!Double.isFinite(speed) || speed <= 0) {
            throw new IllegalArgumentException("Speed must be finite and positive");
        }
        if (!Double.isFinite(reliability) || reliability < 0 || reliability > 1) {
            throw new IllegalArgumentException("Reliability must be between 0 and 1");
        }
        if (!Double.isFinite(operatingCostPerHour) || operatingCostPerHour < 0) {
            throw new IllegalArgumentException("Operating cost must be finite and nonnegative");
        }
    }

    public boolean isAvailableAt(long hour) {
        if (hour < 0) {
            throw new IllegalArgumentException("Simulation hour must be nonnegative");
        }
        return operational && hour >= availableFromHour;
    }
}
