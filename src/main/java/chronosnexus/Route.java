package chronosnexus;

import java.util.Objects;

public record Route(
        Planet source,
        Planet destination,
        int distance,
        double travelTimeHours,
        double minTravelTimeHours,
        double maxTravelTimeHours,
        double fuelCost,
        double risk,
        int maximumCapacity,
        double failureProbability,
        boolean available) {

    public Route {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(destination, "destination");
        if (distance < 0 || maximumCapacity < 0) {
            throw new IllegalArgumentException("Distance and capacity must be nonnegative");
        }
        if (!Double.isFinite(minTravelTimeHours) || !Double.isFinite(travelTimeHours)
                || !Double.isFinite(maxTravelTimeHours) || minTravelTimeHours < 0
                || minTravelTimeHours > travelTimeHours || travelTimeHours > maxTravelTimeHours) {
            throw new IllegalArgumentException(
                    "Travel times must be finite and satisfy 0 <= min <= expected <= max");
        }
        if (!Double.isFinite(fuelCost) || fuelCost < 0) {
            throw new IllegalArgumentException("Fuel cost must be finite and nonnegative");
        }
        validateProbability(risk, "Risk");
        validateProbability(failureProbability, "Failure probability");
    }

    public Route(Planet source, Planet destination, int distance) {
        this(source, destination, distance, 0, 0, 0, 0, 0, 0, 0, true);
    }

    Route withAvailability(boolean available) {
        return new Route(source, destination, distance, travelTimeHours, minTravelTimeHours,
                maxTravelTimeHours, fuelCost, risk, maximumCapacity, failureProbability, available);
    }

    private static void validateProbability(double value, String label) {
        if (!Double.isFinite(value) || value < 0 || value > 1) {
            throw new IllegalArgumentException(label + " must be between 0 and 1");
        }
    }
}
