package chronosnexus;

import java.util.Map;
import java.util.Objects;

/** A named graph vertex with a snapshot of its planetary attributes. */
public record Planet(String name, long population, Map<ResourceType, ResourceInventory> resources,
                     double technologyLevel, double defenseLevel, double strategicImportance,
                     GalaxyPosition position) {
    public Planet {
        Objects.requireNonNull(name, "name");
        if (name.isBlank()) {
            throw new IllegalArgumentException("Planet name must not be blank");
        }
        if (population < 0) {
            throw new IllegalArgumentException("Population must be nonnegative");
        }
        resources = Map.copyOf(resources);
        Objects.requireNonNull(position, "position");
        validateLevel(technologyLevel, "Technology level");
        validateLevel(defenseLevel, "Defense level");
        validateLevel(strategicImportance, "Strategic importance");
    }

    public Planet(String name) {
        this(name, 0, Map.of(), 0, 0, 0, new GalaxyPosition(0, 0, 0));
    }

    // Vertex identity depends only on the name, as in the original graph model.
    @Override
    public boolean equals(Object other) {
        return other instanceof Planet planet && name.equals(planet.name);
    }

    @Override
    public int hashCode() {
        return name.hashCode();
    }

    private static void validateLevel(double level, String label) {
        if (!Double.isFinite(level) || level < 0 || level > 1) {
            throw new IllegalArgumentException(label + " must be between 0 and 1");
        }
    }
}
