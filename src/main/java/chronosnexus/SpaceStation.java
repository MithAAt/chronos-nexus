package chronosnexus;

import java.util.Map;
import java.util.Objects;

/** A station with its own resource inventory at a graph location. */
public record SpaceStation(Planet location, Map<ResourceType, ResourceInventory> resources) {
    public SpaceStation {
        Objects.requireNonNull(location, "location");
        resources = Map.copyOf(resources);
    }
}
