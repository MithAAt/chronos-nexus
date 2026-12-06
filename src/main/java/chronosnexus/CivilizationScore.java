package chronosnexus;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Map;

/** Weighted utility of the scenario's observed and projected metrics. */
public record CivilizationScore(Map<Term, BigDecimal> weights) {
    public CivilizationScore {
        weights = Map.copyOf(weights);
        if (weights.values().stream().anyMatch(weight -> weight.signum() < 0)) {
            throw new IllegalArgumentException("Score weights must be nonnegative");
        }
    }

    /** Values are illustrative points per unit. Unlisted terms have weight zero. */
    public static CivilizationScore defaults() {
        var weights = new EnumMap<Term, BigDecimal>(Term.class);
        for (Term term : Term.values()) {
            weights.put(term, BigDecimal.ONE);
        }
        weights.put(Term.POPULATION_SURVIVAL, BigDecimal.valueOf(4));
        weights.put(Term.MISSION_FAILURES, BigDecimal.valueOf(5));
        weights.put(Term.MISSION_SUCCESS, BigDecimal.valueOf(5));
        weights.put(Term.COMPUTATIONAL_COST, BigDecimal.ZERO);
        return new CivilizationScore(weights);
    }

    public BigDecimal evaluate(Map<Term, BigDecimal> metrics) {
        BigDecimal result = BigDecimal.ZERO;
        for (Term term : Term.values()) {
            BigDecimal contribution = metrics.getOrDefault(term, BigDecimal.ZERO)
                    .multiply(weights.getOrDefault(term, BigDecimal.ZERO));
            result = result.add(term.reward ? contribution : contribution.negate());
        }
        return result;
    }

    public enum Term {
        POPULATION_SURVIVAL(true), RESOURCE_SECURITY(true), ECONOMIC_GROWTH(true),
        SCIENTIFIC_PROGRESS(true), TERRITORIAL_EXPANSION(true), MISSION_SUCCESS(true),
        TRANSPORTATION_COST(false), RESOURCE_WASTE(false), MISSION_FAILURES(false),
        RISK(false), ENERGY_CONSUMPTION(false), COMPUTATIONAL_COST(false);

        private final boolean reward;

        Term(boolean reward) {
            this.reward = reward;
        }
    }
}
