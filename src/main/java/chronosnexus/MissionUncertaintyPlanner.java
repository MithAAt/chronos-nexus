package chronosnexus;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;

import chronosnexus.GalaxyGraph.IdentifiedRoute;
import chronosnexus.MonteCarloSimulator.Estimate;
import chronosnexus.RoutePlanner.Itinerary;

/** Compares policies for an isolated mission and one spacecraft snapshot. */
public final class MissionUncertaintyPlanner {
    private static final Comparator<Candidate> DETERMINISTIC = Comparator
            .comparing(Candidate::nominalHours)
            .thenComparing(Candidate::fuelUsed);
    private static final Comparator<Candidate> UNCERTAINTY_AWARE = Comparator
            .comparingInt((Candidate candidate) -> candidate.estimate().onTime()).reversed()
            .thenComparing(Comparator.comparingInt((Candidate candidate) -> candidate.estimate().completed()).reversed())
            .thenComparing(DETERMINISTIC);

    private final RoutePlanner planner;
    private final MonteCarloSimulator simulator = new MonteCarloSimulator();

    public MissionUncertaintyPlanner(GalaxyGraph graph) {
        planner = new RoutePlanner(graph);
    }

    public Optional<Comparison> compare(Mission mission, Spacecraft ship, long startHour, int trials, long seed) {
        Objects.requireNonNull(mission, "mission");
        Objects.requireNonNull(ship, "ship");
        if (startHour < 0 || trials <= 0) {
            throw new IllegalArgumentException("Expected nonnegative start hour and positive trials");
        }

        long ready = Math.max(startHour, ship.availableFromHour());
        if (mission.status() != Mission.Status.PENDING || !ship.isAvailableAt(ready)
                || ready > mission.deadlineHour() || mission.cargoAmount() > ship.maximumCargoCapacity()
                || ship.speed() < mission.requirements().minimumSpeed()
                || ship.reliability() < mission.requirements().minimumReliability()) {
            return Optional.empty();
        }

        long deadline = mission.deadlineHour() - ready;
        List<Itinerary> repositioning = routes(ship.location(), mission.origin(), ship.speed(), deadline, edge -> true);
        List<Itinerary> delivery = routes(mission.origin(), mission.destination(), ship.speed(), deadline,
                edge -> mission.cargoAmount() <= edge.route().maximumCapacity());
        List<Candidate> candidates = new ArrayList<>();
        for (Itinerary reposition : repositioning) {
            for (Itinerary cargo : delivery) {
                evaluate(mission, ship, reposition, cargo, deadline, trials, seed).ifPresent(candidates::add);
            }
        }
        if (candidates.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Comparison(candidates,
                candidates.stream().min(DETERMINISTIC).orElseThrow(),
                candidates.stream().min(UNCERTAINTY_AWARE).orElseThrow()));
    }

    private List<Itinerary> routes(Planet from, Planet to, double speed, long deadline,
                                  Predicate<IdentifiedRoute> allows) {
        Predicate<IdentifiedRoute> feasible = edge -> allows.test(edge) && nominal(edge.route(), speed) <= deadline;
        return Stream.of(
                        planner.constrainedRoute(from, to, feasible,
                                route -> BigDecimal.valueOf(nominal(route, speed))),
                        planner.constrainedRoute(from, to, feasible, route -> BigDecimal.valueOf(route.fuelCost())),
                        planner.constrainedRoute(from, to,
                                edge -> feasible.test(edge) && edge.route().failureProbability() < 1,
                                route -> BigDecimal.valueOf(-Math.log1p(-route.failureProbability()))))
                .flatMap(Optional::stream).distinct().toList();
    }

    private Optional<Candidate> evaluate(Mission mission, Spacecraft ship, Itinerary reposition, Itinerary delivery,
                                         long deadline, int trials, long seed) {
        BigDecimal repositionFuel = fuel(reposition.segments().stream().map(IdentifiedRoute::route).toList());
        BigDecimal departureFuel = BigDecimal.valueOf(ship.currentFuel()).subtract(repositionFuel);
        List<Route> cargo = delivery.segments().stream().map(IdentifiedRoute::route).toList();
        BigDecimal cargoFuel = fuel(cargo);
        if (departureFuel.compareTo(cargoFuel) < 0 || departureFuel.compareTo(
                BigDecimal.valueOf(mission.requirements().minimumDepartureFuel())) < 0) {
            return Optional.empty();
        }

        List<Route> all = Stream.concat(reposition.segments().stream(), delivery.segments().stream())
                .map(IdentifiedRoute::route).toList();
        BigDecimal nominalHours = all.stream().map(route -> BigDecimal.valueOf(nominal(route, ship.speed())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (nominalHours.compareTo(BigDecimal.valueOf(deadline)) > 0) {
            return Optional.empty();
        }
        BigDecimal cost = nominalHours.multiply(BigDecimal.valueOf(ship.operatingCostPerHour()));
        return Optional.of(new Candidate(reposition, delivery, nominalHours, repositionFuel.add(cargoFuel),
                cost, simulator.simulate(all, ship.speed(), deadline, trials, seed)));
    }

    private static BigDecimal fuel(List<Route> routes) {
        return routes.stream().map(route -> BigDecimal.valueOf(route.fuelCost())).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static double nominal(Route route, double speed) {
        return Math.max(route.travelTimeHours(), route.distance() / speed);
    }

    public record Candidate(Itinerary reposition, Itinerary delivery, BigDecimal nominalHours, BigDecimal fuelUsed,
                            BigDecimal nominalOperatingCost, Estimate estimate) {
    }

    public record Comparison(List<Candidate> candidates, Candidate deterministic, Candidate uncertaintyAware) {
        public Comparison {
            candidates = List.copyOf(candidates);
        }
    }
}
