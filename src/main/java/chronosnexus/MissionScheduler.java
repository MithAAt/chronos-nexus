package chronosnexus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;

import chronosnexus.GalaxyGraph.IdentifiedRoute;
import chronosnexus.RoutePlanner.Itinerary;

public final class MissionScheduler {
    private static final Comparator<Job> JOB_ORDER = Comparator
            .comparingInt((Job job) -> job.mission().priority()).reversed()
            .thenComparingLong(job -> job.mission().deadlineHour())
            .thenComparing(Comparator.comparingDouble((Job job) -> job.mission().importance()).reversed())
            .thenComparing(job -> job.mission().id());

    private static final Comparator<ScheduledMission> ASSIGNMENT_ORDER = Comparator
            .comparingLong(ScheduledMission::arrivalHour)
            .thenComparing(ScheduledMission::fuelUsed)
            .thenComparing(ScheduledMission::spacecraftId);

    private final GalaxyGraph graph;
    private final RoutePlanner routes;

    public MissionScheduler(GalaxyGraph graph) {
        this.graph = Objects.requireNonNull(graph, "graph");
        this.routes = new RoutePlanner(graph);
    }

    /** Schedules missions without inventory constraints when no stock snapshots are supplied. */
    public Schedule schedule(List<Mission> missions, List<Spacecraft> fleet, long startHour) {
        return scheduleJobs(missions.stream().map(mission -> new Job(mission, Optional.empty())).toList(),
                fleet, startHour, new StockReservations(List.of(), startHour, 0));
    }

    Schedule scheduleJobs(List<Job> jobs, List<Spacecraft> fleet, long startHour, StockReservations stocks) {
        return scheduleJobs(jobs, fleet, startHour, stocks, List.of(), Map.of());
    }

    Schedule scheduleJobs(List<Job> jobs, List<Spacecraft> fleet, long startHour, StockReservations stocks,
                          List<ScheduledMission> fixed, Map<String, StockReservations.Transfer> transfers) {
        if (startHour < 0) {
            throw new IllegalArgumentException("Start hour must be nonnegative");
        }
        Map<String, ShipState> states = new HashMap<>();
        for (Spacecraft craft : fleet) {
            requireLocation(craft.location());
            ShipState state = new ShipState(craft, craft.location(), BigDecimal.valueOf(craft.currentFuel()),
                    Math.max(startHour, craft.availableFromHour()));
            if (states.putIfAbsent(craft.id(), state) != null) {
                throw new IllegalArgumentException("Duplicate spacecraft ID: " + craft.id());
            }
        }
        Set<String> missionIds = new HashSet<>();
        for (Job job : jobs) {
            Mission mission = job.mission();
            requireLocation(mission.origin());
            requireLocation(mission.destination());
            if (!missionIds.add(mission.id())) {
                throw new IllegalArgumentException("Duplicate mission ID: " + mission.id());
            }
        }

        Map<Long, Long> reservedCargo = new HashMap<>();
        List<ScheduledMission> scheduled = new ArrayList<>(fixed);
        for (ScheduledMission assignment : fixed) {
            ShipState ship = states.get(assignment.spacecraftId());
            if (ship != null) {
                reserveShip(states, assignment, ship);
                reserveCargo(reservedCargo, assignment.mission().cargoAmount(),
                        PlanInvalidationDetector.remainingCargo(assignment, ship.craft().speed(), startHour));
            }
            var transfer = transfers.get(assignment.mission().id());
            if (transfer != null) {
                stocks.commit(transfer, assignment);
            }
        }
        List<UnscheduledMission> unscheduled = new ArrayList<>();
        for (Job job : jobs.stream().sorted(JOB_ORDER).toList()) {
            Mission mission = job.mission();
            if (mission.status() != Mission.Status.PENDING) {
                unscheduled.add(new UnscheduledMission(mission, Reason.NOT_PENDING));
                continue;
            }
            Choice best = new Choice(null, Reason.NO_OPERATIONAL_SPACECRAFT);
            for (ShipState state : states.values()) {
                best = best.betterOf(evaluate(job, state, reservedCargo, stocks));
            }
            if (best.assignment() == null) {
                unscheduled.add(new UnscheduledMission(mission, best.reason()));
                continue;
            }
            ScheduledMission assignment = best.assignment();
            ShipState state = states.get(assignment.spacecraftId());
            reserveShip(states, assignment, state);
            reserveCargo(reservedCargo, mission.cargoAmount(), assignment.delivery().segments());
            job.transfer().ifPresent(transfer -> stocks.commit(transfer, assignment));
            scheduled.add(assignment);
        }
        return new Schedule(scheduled, unscheduled);
    }

    private static void reserveShip(Map<String, ShipState> states, ScheduledMission assignment, ShipState state) {
        states.put(assignment.spacecraftId(), new ShipState(state.craft(), assignment.mission().destination(),
                state.fuel().subtract(assignment.fuelUsed()), Math.max(state.availableHour(), assignment.arrivalHour())));
    }

    private static void reserveCargo(Map<Long, Long> reserved, long amount, List<IdentifiedRoute> segments) {
        for (IdentifiedRoute edge : segments) {
            reserved.merge(edge.id(), amount, Long::sum);
        }
    }

    private Choice evaluate(Job job, ShipState state, Map<Long, Long> reservedCargo, StockReservations stocks) {
        Mission mission = job.mission();
        Spacecraft ship = state.craft();
        if (!ship.operational()) {
            return new Choice(null, Reason.NO_OPERATIONAL_SPACECRAFT);
        }
        if (ship.maximumCargoCapacity() < mission.cargoAmount()
                || ship.speed() < mission.requirements().minimumSpeed()
                || ship.reliability() < mission.requirements().minimumReliability()) {
            return new Choice(null, Reason.INSUFFICIENT_CARGO_OR_CAPABILITY);
        }
        List<Itinerary> repositioning = candidates(state.location(), mission.origin(), ship.speed(), edge -> true);
        List<Itinerary> delivery = candidates(mission.origin(), mission.destination(), ship.speed(),
                edge -> mission.cargoAmount() <= edge.route().maximumCapacity()
                        - reservedCargo.getOrDefault(edge.id(), 0L));
        if (repositioning.isEmpty() || delivery.isEmpty()) {
            return new Choice(null, Reason.NO_ROUTE_WITH_CAPACITY);
        }

        Choice best = new Choice(null, Reason.INSUFFICIENT_FUEL);
        for (Itinerary reposition : repositioning) {
            for (Itinerary cargo : delivery) {
                best = best.betterOf(testTrip(job, state, reposition, cargo, stocks));
            }
        }
        return best;
    }

    private Choice testTrip(Job job, ShipState state, Itinerary reposition, Itinerary delivery,
                            StockReservations stocks) {
        Mission mission = job.mission();
        BigDecimal repositionFuel = fuel(reposition);
        BigDecimal used = repositionFuel.add(fuel(delivery));
        if (state.fuel().compareTo(used) < 0 || state.fuel().subtract(repositionFuel)
                .compareTo(BigDecimal.valueOf(mission.requirements().minimumDepartureFuel())) < 0) {
            return new Choice(null, Reason.INSUFFICIENT_FUEL);
        }

        long deadline = mission.deadlineHour();
        if (job.transfer().filter(StockReservations.Transfer::preventive).isPresent()) {
            deadline--;
        }
        if (deadline < state.availableHour()) {
            return new Choice(null, Reason.DEADLINE);
        }
        double speed = state.craft().speed();
        BigDecimal repositionTime = duration(reposition, speed);
        BigDecimal totalTime = repositionTime.add(duration(delivery, speed));
        if (totalTime.compareTo(BigDecimal.valueOf(deadline - state.availableHour())) > 0) {
            return new Choice(null, Reason.DEADLINE);
        }
        long hours = totalTime.longValueExact();
        long repositionHours = repositionTime.longValueExact();
        long earliest = state.availableHour();
        ScheduledMission assignment = assignment(mission, state, reposition, delivery, earliest,
                repositionHours, hours, used);
        if (job.transfer().isEmpty() || stocks.allows(job.transfer().orElseThrow(), assignment)) {
            return new Choice(assignment, null);
        }

        long latest = deadline - hours;
        if (latest != earliest) {
            assignment = assignment(mission, state, reposition, delivery, latest, repositionHours, hours, used);
            if (stocks.allows(job.transfer().orElseThrow(), assignment)) {
                return new Choice(assignment, null);
            }
        }
        return new Choice(null, Reason.STOCK_OR_STORAGE);
    }

    private static ScheduledMission assignment(Mission mission, ShipState state, Itinerary reposition,
                                               Itinerary delivery, long start, long repositionHours,
                                               long hours, BigDecimal fuel) {
        return new ScheduledMission(mission, state.craft().id(), reposition, delivery,
                start, start + repositionHours, start + hours, fuel);
    }

    private List<Itinerary> candidates(Planet from, Planet to, double speed, Predicate<IdentifiedRoute> allows) {
        return Stream.of(
                        routes.constrainedRoute(from, to, allows, route -> duration(route, speed)),
                        routes.constrainedRoute(from, to, allows, route -> BigDecimal.valueOf(route.fuelCost())))
                .flatMap(Optional::stream).distinct().toList();
    }

    private static BigDecimal duration(Itinerary itinerary, double speed) {
        return itinerary.segments().stream().map(edge -> duration(edge.route(), speed))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    static BigDecimal duration(Route route, double speed) {
        BigDecimal expected = BigDecimal.valueOf(route.travelTimeHours()).setScale(0, RoundingMode.CEILING);
        BigDecimal flight = BigDecimal.valueOf(route.distance())
                .divide(BigDecimal.valueOf(speed), 0, RoundingMode.CEILING);
        return expected.max(flight);
    }

    private static BigDecimal fuel(Itinerary itinerary) {
        return itinerary.segments().stream().map(edge -> BigDecimal.valueOf(edge.route().fuelCost()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private void requireLocation(Planet planet) {
        if (!graph.getPlanets().contains(planet)) {
            throw new IllegalArgumentException("Location is not in the graph: " + planet.name());
        }
    }

    public enum Reason {
        NOT_PENDING, NO_OPERATIONAL_SPACECRAFT, INSUFFICIENT_CARGO_OR_CAPABILITY,
        NO_ROUTE_WITH_CAPACITY, INSUFFICIENT_FUEL, DEADLINE, STOCK_OR_STORAGE
    }

    public record ScheduledMission(Mission mission, String spacecraftId, Itinerary reposition, Itinerary delivery,
                                   long repositionDepartureHour, long departureHour, long arrivalHour,
                                   BigDecimal fuelUsed) {
    }

    public record UnscheduledMission(Mission mission, Reason reason) {
    }

    public record Schedule(List<ScheduledMission> scheduled, List<UnscheduledMission> unscheduled) {
        public Schedule {
            scheduled = List.copyOf(scheduled);
            unscheduled = List.copyOf(unscheduled);
        }
    }

    record Job(Mission mission, Optional<StockReservations.Transfer> transfer) {
    }

    private record ShipState(Spacecraft craft, Planet location, BigDecimal fuel, long availableHour) {
    }

    private record Choice(ScheduledMission assignment, Reason reason) {
        Choice betterOf(Choice other) {
            if (assignment != null) {
                return other.assignment != null && ASSIGNMENT_ORDER.compare(other.assignment, assignment) < 0
                        ? other : this;
            }
            return other.assignment != null || other.reason.ordinal() > reason.ordinal() ? other : this;
        }
    }
}
