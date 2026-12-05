package chronosnexus;

import java.util.Map;
import java.util.Objects;

/** A settlement with its own resource inventory at a graph location. */
public record Colony(Planet location, long population, Map<ResourceType, ResourceInventory> resources) {
    public Colony {
        Objects.requireNonNull(location, "location");
        if (population < 0) {
            throw new IllegalArgumentException("Population must be nonnegative");
        }
        resources = Map.copyOf(resources);
    }
}
