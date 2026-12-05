package chronosnexus;

import java.util.Map;
import java.util.Objects;

/** A proposed investment. Impact estimates do not mutate the galaxy or its inventories. */
public record InfrastructureCandidate(String id, Planet location, Type type, long constructionCost,
                                      long strategicBenefit, Map<ResourceType, Long> dailyResourceImpact,
                                      long populationImpact, long dailyEnergyImpact, long constructionDays) {
    public InfrastructureCandidate {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(location, "location");
        Objects.requireNonNull(type, "type");
        dailyResourceImpact = Map.copyOf(dailyResourceImpact);
        if (id.isBlank()) {
            throw new IllegalArgumentException("Infrastructure ID must not be blank");
        }
        if (constructionCost < 0 || strategicBenefit < 0 || constructionDays < 0) {
            throw new IllegalArgumentException("Cost, strategic benefit, and construction days must be nonnegative");
        }
    }

    public enum Type {
        ENERGY_PLANT, FARM, HOSPITAL, FACTORY, DEFENSE_SYSTEM, RESEARCH_STATION, SPACEPORT, MINING_FACILITY
    }
}
