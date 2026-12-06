package chronosnexus;

import java.util.List;
import java.util.Optional;
import java.util.Random;

/** Samples a fixed itinerary without changing any of its inputs. */
public final class MonteCarloSimulator {
    public Estimate simulate(List<Route> itinerary, double speed, long hoursUntilDeadline, int trials, long seed) {
        itinerary = List.copyOf(itinerary);
        if (!Double.isFinite(speed) || speed <= 0 || hoursUntilDeadline < 0 || trials <= 0) {
            throw new IllegalArgumentException("Expected positive finite speed, nonnegative hours, and positive trials");
        }

        double exactSuccess = 1;
        for (Route route : itinerary) {
            exactSuccess *= route.available() ? 1 - route.failureProbability() : 0;
        }
        if (itinerary.stream().anyMatch(route -> !route.available() || route.failureProbability() == 1)) {
            return new Estimate(trials, 0, 0, exactSuccess, Optional.empty());
        }

        double[] floors = new double[itinerary.size()];
        double upperBound = 0;
        for (int i = 0; i < floors.length; i++) {
            Route route = itinerary.get(i);
            floors[i] = route.distance() / speed;
            upperBound += Math.max(floors[i], route.maxTravelTimeHours());
        }
        if (!Double.isFinite(upperBound)) {
            throw new IllegalArgumentException("Maximum itinerary duration exceeds the numeric range");
        }

        Random random = new Random(seed);
        int completed = 0;
        int onTime = 0;
        double min = Double.POSITIVE_INFINITY;
        double max = 0;
        double meanScaled = 0;
        double squaredScaled = 0;
        double meanDelay = 0;
        for (int trial = 0; trial < trials; trial++) {
            double hours = sampleItinerary(itinerary, floors, random);
            if (hours < 0) {
                continue;
            }
            completed++;
            if (hours <= hoursUntilDeadline) {
                onTime++;
            }
            min = Math.min(min, hours);
            max = Math.max(max, hours);

            // Scale before updating the variance so that even very large durations fit in a double.
            double scaled = upperBound == 0 ? 0 : hours / upperBound;
            double delta = scaled - meanScaled;
            meanScaled += delta / completed;
            squaredScaled += delta * (scaled - meanScaled);
            double delay = Math.max(0, hours - hoursUntilDeadline);
            meanDelay += (delay - meanDelay) / completed;
        }
        Optional<TravelStats> times = completed == 0 ? Optional.empty()
                : Optional.of(new TravelStats(min, max, meanScaled * upperBound,
                        Math.sqrt(Math.max(0, squaredScaled / completed)) * upperBound, meanDelay));
        return new Estimate(trials, completed, onTime, exactSuccess, times);
    }

    private static double sampleItinerary(List<Route> itinerary, double[] floors, Random random) {
        double hours = 0;
        for (int i = 0; i < floors.length; i++) {
            Route route = itinerary.get(i);
            if (random.nextDouble() < route.failureProbability()) {
                return -1;
            }
            hours += Math.max(floors[i], sampleHours(route, random.nextDouble()));
        }
        return hours;
    }

    private static double sampleHours(Route route, double uniform) {
        double min = route.minTravelTimeHours();
        double expected = route.travelTimeHours();
        double max = route.maxTravelTimeHours();
        if (expected == min || expected == max) {
            return expected;
        }
        double power = (max - expected) / (expected - min);
        return min + (max - min) * Math.pow(uniform, power);
    }

    public record Estimate(int trials, int completed, int onTime, double analyticalSuccess,
                           Optional<TravelStats> successfulTrips) {
        public double successProbability() {
            return completed / (double) trials;
        }

        public double onTimeProbability() {
            return onTime / (double) trials;
        }

        public double lateArrivalProbability() {
            return (completed - onTime) / (double) trials;
        }
    }

    public record TravelStats(double minHours, double maxHours, double meanHours, double standardDeviationHours,
                              double meanDelayHours) {
    }
}
