package chronosnexus;

import java.math.BigDecimal;

/** Coefficients expressed in score units per unit of each route metric. */
public record RouteWeights(double distance, double fuel, double time, double risk, double reliability) {
    public RouteWeights {
        for (double weight : new double[] {distance, fuel, time, risk, reliability}) {
            if (!Double.isFinite(weight) || weight < 0) {
                throw new IllegalArgumentException("Weights must be finite and nonnegative");
            }
        }
        if (distance == 0 && fuel == 0 && time == 0 && risk == 0 && reliability == 0) {
            throw new IllegalArgumentException("At least one weight must be positive");
        }
    }

    boolean allows(Route route) {
        return reliability == 0 || route.failureProbability() < 1;
    }

    BigDecimal score(Route route) {
        BigDecimal score = weighted(distance, route.distance())
                .add(weighted(fuel, route.fuelCost()))
                .add(weighted(time, route.travelTimeHours()))
                .add(weighted(risk, route.risk()));
        if (reliability > 0) {
            double failurePenalty = -Math.log1p(-route.failureProbability());
            score = score.add(weighted(reliability, failurePenalty));
        }
        return score;
    }

    private static BigDecimal weighted(double weight, double metric) {
        return weight == 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(weight).multiply(BigDecimal.valueOf(metric));
    }
}
