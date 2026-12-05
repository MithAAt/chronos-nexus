package chronosnexus;

import java.util.Objects;

/** An input describing one change at a simulation hour. */
public record Event(long hour, double severity, Change change) {
    public Event {
        requireNonnegative(hour, "Event hour");
        if (!Double.isFinite(severity) || severity < 0 || severity > 1) {
            throw new IllegalArgumentException("Event severity must be between 0 and 1");
        }
        Objects.requireNonNull(change, "change");
    }

    public sealed interface Change permits RouteAvailabilityChanged, RouteRiskChanged, RouteCapacityChanged,
            SpacecraftAvailabilityChanged, ResourceInventoryChanged, MissionRequested,
            MissionStatusChanged, MissionTermsChanged, ColonyDiscovered, PopulationChanged {
    }

    public record RouteAvailabilityChanged(long routeId, boolean available) implements Change {
        public RouteAvailabilityChanged {
            requireRouteId(routeId);
        }
    }

    public record RouteRiskChanged(long routeId, double risk) implements Change {
        public RouteRiskChanged {
            requireRouteId(routeId);
            if (!Double.isFinite(risk) || risk < 0 || risk > 1) {
                throw new IllegalArgumentException("Route risk must be between 0 and 1");
            }
        }
    }

    public record RouteCapacityChanged(long routeId, int maximumCapacity) implements Change {
        public RouteCapacityChanged {
            requireRouteId(routeId);
            requireNonnegative(maximumCapacity, "Route capacity");
        }
    }

    public record SpacecraftAvailabilityChanged(String spacecraftId, boolean operational,
                                                 long availableFromHour) implements Change {
        public SpacecraftAvailabilityChanged {
            requireId(spacecraftId, "Spacecraft ID");
            requireNonnegative(availableFromHour, "Availability hour");
        }
    }

    public enum InventoryOwner {
        PLANET, COLONY, SPACE_STATION
    }

    public record ResourceInventoryChanged(Planet location, InventoryOwner owner,
                                           ResourceType resource, ResourceInventory inventory) implements Change {
        public ResourceInventoryChanged {
            Objects.requireNonNull(location, "location");
            Objects.requireNonNull(owner, "owner");
            Objects.requireNonNull(resource, "resource");
            Objects.requireNonNull(inventory, "inventory");
        }
    }

    public record MissionRequested(Mission mission) implements Change {
        public MissionRequested {
            Objects.requireNonNull(mission, "mission");
        }
    }

    public record MissionStatusChanged(String missionId, Mission.Status status) implements Change {
        public MissionStatusChanged {
            requireId(missionId, "Mission ID");
            Objects.requireNonNull(status, "status");
        }
    }

    public record MissionTermsChanged(String missionId, int priority, long deadlineHour) implements Change {
        public MissionTermsChanged {
            requireId(missionId, "Mission ID");
            requireNonnegative(priority, "Mission priority");
            requireNonnegative(deadlineHour, "Mission deadline");
        }
    }

    public record ColonyDiscovered(Colony colony) implements Change {
        public ColonyDiscovered {
            Objects.requireNonNull(colony, "colony");
        }
    }

    public record PopulationChanged(Planet planet, long population) implements Change {
        public PopulationChanged {
            Objects.requireNonNull(planet, "planet");
            requireNonnegative(population, "Population");
        }
    }

    private static void requireRouteId(long routeId) {
        if (routeId <= 0) {
            throw new IllegalArgumentException("Route ID must be positive");
        }
    }

    private static void requireId(String id, String label) {
        Objects.requireNonNull(id, label);
        if (id.isBlank()) {
            throw new IllegalArgumentException(label + " must not be blank");
        }
    }

    private static void requireNonnegative(long value, String label) {
        if (value < 0) {
            throw new IllegalArgumentException(label + " must be nonnegative");
        }
    }
}
