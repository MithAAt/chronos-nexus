package chronosnexus;

import java.util.Objects;

public record Mission(String id, Type type, Planet origin, Planet destination, ResourceType cargoType,
                      long cargoAmount, int priority, double importance, long deadlineHour,
                      Requirements requirements, Status status) {
    public Mission {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(origin, "origin");
        Objects.requireNonNull(destination, "destination");
        Objects.requireNonNull(cargoType, "cargoType");
        Objects.requireNonNull(requirements, "requirements");
        Objects.requireNonNull(status, "status");
        if (id.isBlank() || cargoAmount < 0 || priority < 0 || deadlineHour < 0) {
            throw new IllegalArgumentException("Mission ID must be nonblank and cargo, priority, and deadline nonnegative");
        }
        if (!Double.isFinite(importance) || importance < 0 || importance > 1) {
            throw new IllegalArgumentException("Importance must be between 0 and 1");
        }
    }

    public enum Type {
        RESUPPLY, EMERGENCY, EXPLORATION
    }

    public enum Status {
        PENDING, SCHEDULED, IN_PROGRESS, COMPLETED, FAILED, CANCELLED
    }

    /** Mission-specific capability thresholds in addition to carrying the requested cargo amount. */
    public record Requirements(double minimumSpeed, double minimumReliability, double minimumDepartureFuel) {
        public Requirements {
            if (!Double.isFinite(minimumSpeed) || minimumSpeed < 0
                    || !Double.isFinite(minimumDepartureFuel) || minimumDepartureFuel < 0) {
                throw new IllegalArgumentException("Minimum speed and fuel must be finite and nonnegative");
            }
            if (!Double.isFinite(minimumReliability) || minimumReliability < 0 || minimumReliability > 1) {
                throw new IllegalArgumentException("Minimum reliability must be between 0 and 1");
            }
        }
    }
}
