package chronosnexus;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import chronosnexus.EventProcessor.InventoryKey;
import chronosnexus.GalaxyGraph.IdentifiedRoute;
import chronosnexus.MissionScheduler.Schedule;
import chronosnexus.MissionScheduler.ScheduledMission;
import chronosnexus.StockReservations.Ledger;
import chronosnexus.StockReservations.Movement;

/** Validates a frozen schedule against the event state without generating new assignments. */
public final class PlanInvalidationDetector {
    private final List<Decision> decisions;

    public PlanInvalidationDetector(Schedule schedule) {
        this(schedule, Map.of());
    }

    public PlanInvalidationDetector(PreventiveSupplyPlanner.Plan plan) {
        this(plan.schedule(), transfers(plan));
    }

    PlanInvalidationDetector(Schedule schedule, Map<String, StockReservations.Transfer> transfers) {
        Map<String, String> previousByShip = new HashMap<>();
        List<Decision> indexed = new ArrayList<>();
        for (ScheduledMission assignment : schedule.scheduled()) {
            Mission mission = assignment.mission();
            InventoryKey origin = null;
            InventoryKey destination = null;
            var transfer = transfers.get(mission.id());
            if (transfer != null) {
                origin = new InventoryKey(transfer.origin(), mission.cargoType());
                destination = new InventoryKey(transfer.destination(), mission.cargoType());
            }
            List<Long> ids = new ArrayList<>();
            assignment.reposition().segments().forEach(edge -> ids.add(edge.id()));
            assignment.delivery().segments().forEach(edge -> ids.add(edge.id()));
            var dependencies = new Dependencies(mission.id(), assignment.spacecraftId(), ids,
                    Optional.ofNullable(origin), Optional.ofNullable(destination),
                    Optional.ofNullable(previousByShip.put(assignment.spacecraftId(), mission.id())));
            indexed.add(new Decision(assignment, dependencies, transfer != null && transfer.preventive()));
        }
        decisions = List.copyOf(indexed);
    }

    public List<Dependencies> dependencies() {
        return decisions.stream().map(Decision::dependencies).toList();
    }

    public List<Assessment> assess(EventProcessor state) {
        Map<String, Assessment> assessments = new HashMap<>();
        Map<Long, Long> routeReservations = new HashMap<>();
        Map<InventoryKey, Ledger> ledgers = new HashMap<>();
        List<Assessment> results = new ArrayList<>();
        for (Decision decision : decisions) {
            ScheduledMission assignment = decision.assignment();
            Dependencies dependencies = decision.dependencies();
            Mission mission = state.mission(dependencies.missionId());
            List<RouteUse> routes = routeUses(assignment, state.spacecraft(dependencies.spacecraftId()).speed());
            Assessment assessment = assessDecision(state, decision, mission, routes, assessments,
                    routeReservations, ledgers);
            assessments.put(mission.id(), assessment);
            results.add(assessment);
            if (assessment.status() != Status.INVALID) {
                bookInventory(state, dependencies, assignment, ledgers);
                if (assessment.status() != Status.ELAPSED) {
                    for (RouteUse use : routes) {
                        if (use.cargo() && use.end().compareTo(BigDecimal.valueOf(state.hour())) >= 0) {
                            routeReservations.merge(use.edge().id(), mission.cargoAmount(), Long::sum);
                        }
                    }
                }
            }
        }
        return List.copyOf(results);
    }

    private static Assessment assessDecision(EventProcessor state, Decision decision, Mission mission,
                                               List<RouteUse> routes, Map<String, Assessment> assessments,
                                               Map<Long, Long> routeReservations, Map<InventoryKey, Ledger> ledgers) {
        ScheduledMission assignment = decision.assignment();
        Dependencies dependencies = decision.dependencies();
        String missionId = mission.id();
        if (mission.status() == Mission.Status.FAILED || mission.status() == Mission.Status.CANCELLED) {
            return invalid(missionId, Reason.MISSION_TERMINATED, mission.status().name());
        }
        if (mission.status() == Mission.Status.COMPLETED) {
            return new Assessment(missionId, Status.ELAPSED, Reason.NONE, "");
        }
        if (assignment.arrivalHour() < state.hour()) {
            return invalid(missionId, Reason.MISSED_ARRIVAL, Long.toString(assignment.arrivalHour()));
        }
        if (dependencies.previousMissionId().map(assessments::get)
                .filter(previous -> previous.status() == Status.INVALID).isPresent()) {
            return invalid(missionId, Reason.PREVIOUS_MISSION_INVALID, dependencies.previousMissionId().orElseThrow());
        }
        var ship = state.spacecraft(dependencies.spacecraftId());
        if (!ship.operational() || ship.availableFromHour() > Math.max(state.hour(), assignment.repositionDepartureHour())) {
            return invalid(missionId, Reason.SPACECRAFT_UNAVAILABLE, ship.id());
        }
        long allowedArrival = mission.deadlineHour() - (decision.preventive() ? 1 : 0);
        if (assignment.arrivalHour() > allowedArrival) {
            return invalid(missionId, Reason.DEADLINE_CHANGED, Long.toString(mission.deadlineHour()));
        }

        boolean riskChanged = false;
        Set<Long> cargoRoutes = new LinkedHashSet<>();
        for (RouteUse use : routes) {
            if (use.end().compareTo(BigDecimal.valueOf(state.hour())) < 0) {
                continue;
            }
            long id = use.edge().id();
            Route current = state.route(id);
            if (!current.available()) {
                return invalid(missionId, Reason.ROUTE_BLOCKED, Long.toString(id));
            }
            if (use.cargo() && cargoRoutes.add(id)
                    && mission.cargoAmount() > current.maximumCapacity() - routeReservations.getOrDefault(id, 0L)) {
                return invalid(missionId, Reason.ROUTE_CAPACITY_EXCEEDED, Long.toString(id));
            }
            riskChanged |= Double.compare(current.risk(), use.edge().route().risk()) != 0;
        }
        if (!canBookInventory(state, dependencies, assignment, ledgers)) {
            return invalid(missionId, Reason.INVENTORY_RESERVATION_FAILED, "Stock or storage at the booked hour");
        }
        if (mission.priority() != assignment.mission().priority() || mission.deadlineHour() != assignment.mission().deadlineHour()) {
            return new Assessment(missionId, Status.REVIEW, Reason.MISSION_TERMS_CHANGED, "");
        }
        if (riskChanged) {
            return new Assessment(missionId, Status.REVIEW, Reason.ROUTE_RISK_CHANGED, "");
        }
        return new Assessment(missionId, Status.UNAFFECTED, Reason.NONE, "");
    }

    private static boolean canBookInventory(EventProcessor state, Dependencies dependencies,
                                             ScheduledMission assignment, Map<InventoryKey, Ledger> ledgers) {
        long amount = assignment.mission().cargoAmount();
        return dependencies.originInventory().map(key -> canBook(state, key, assignment.departureHour(),
                Movement.withdrawal(amount), ledgers)).orElse(true)
                && dependencies.destinationInventory().map(key -> canBook(state, key, assignment.arrivalHour(),
                        Movement.receipt(amount), ledgers)).orElse(true);
    }

    private static boolean canBook(EventProcessor state, InventoryKey key, long hour, Movement movement,
                                   Map<InventoryKey, Ledger> ledgers) {
        var snapshot = state.inventory(key);
        return hour < snapshot.observedHour() || ledger(key, snapshot, ledgers).canBook(hour, movement);
    }

    private static void bookInventory(EventProcessor state, Dependencies dependencies,
                                      ScheduledMission assignment, Map<InventoryKey, Ledger> ledgers) {
        long amount = assignment.mission().cargoAmount();
        dependencies.originInventory().ifPresent(key -> book(state, key, assignment.departureHour(),
                Movement.withdrawal(amount), ledgers));
        dependencies.destinationInventory().ifPresent(key -> book(state, key, assignment.arrivalHour(),
                Movement.receipt(amount), ledgers));
    }

    private static void book(EventProcessor state, InventoryKey key, long hour, Movement movement,
                             Map<InventoryKey, Ledger> ledgers) {
        var snapshot = state.inventory(key);
        if (hour >= snapshot.observedHour()) {
            ledger(key, snapshot, ledgers).book(hour, movement);
        }
    }

    private static Ledger ledger(InventoryKey key, EventProcessor.InventorySnapshot snapshot,
                                 Map<InventoryKey, Ledger> ledgers) {
        return ledgers.computeIfAbsent(key, ignored -> new Ledger(snapshot.inventory(), snapshot.observedHour(),
                StockForecaster.forecast(snapshot.inventory(), 0)));
    }

    static List<IdentifiedRoute> remainingCargo(ScheduledMission assignment, double speed, long hour) {
        List<RouteUse> uses = new ArrayList<>();
        addUses(uses, assignment.delivery().segments(), assignment.departureHour(), speed, true);
        BigDecimal now = BigDecimal.valueOf(hour);
        return uses.stream().filter(use -> use.end().compareTo(now) >= 0).map(RouteUse::edge).toList();
    }

    private static List<RouteUse> routeUses(ScheduledMission assignment, double speed) {
        List<RouteUse> uses = new ArrayList<>();
        addUses(uses, assignment.reposition().segments(), assignment.repositionDepartureHour(), speed, false);
        addUses(uses, assignment.delivery().segments(), assignment.departureHour(), speed, true);
        return uses;
    }

    private static void addUses(List<RouteUse> uses, List<IdentifiedRoute> segments, long start, double speed,
                                boolean cargo) {
        BigDecimal time = BigDecimal.valueOf(start);
        for (IdentifiedRoute edge : segments) {
            time = time.add(MissionScheduler.duration(edge.route(), speed));
            uses.add(new RouteUse(edge, time, cargo));
        }
    }

    static Map<String, StockReservations.Transfer> transfers(PreventiveSupplyPlanner.Plan plan) {
        Map<String, StockReservations.Transfer> transfers = new HashMap<>();
        for (var candidate : plan.candidates()) {
            var proposal = candidate.proposal();
            transfers.put(candidate.mission().id(), new StockReservations.Transfer(proposal.origin(), proposal.destination()));
        }
        return transfers;
    }

    private static Assessment invalid(String missionId, Reason reason, String detail) {
        return new Assessment(missionId, Status.INVALID, reason, detail);
    }

    public enum Status {
        UNAFFECTED, REVIEW, INVALID, ELAPSED
    }

    public enum Reason {
        NONE, MISSION_TERMINATED, MISSED_ARRIVAL, PREVIOUS_MISSION_INVALID, SPACECRAFT_UNAVAILABLE, DEADLINE_CHANGED,
        ROUTE_BLOCKED, ROUTE_CAPACITY_EXCEEDED, INVENTORY_RESERVATION_FAILED, MISSION_TERMS_CHANGED, ROUTE_RISK_CHANGED
    }

    public record Assessment(String missionId, Status status, Reason reason, String detail) {
    }

    public record Dependencies(String missionId, String spacecraftId, List<Long> routeIds,
                               Optional<InventoryKey> originInventory, Optional<InventoryKey> destinationInventory,
                               Optional<String> previousMissionId) {
        public Dependencies {
            routeIds = List.copyOf(routeIds);
        }
    }

    private record Decision(ScheduledMission assignment, Dependencies dependencies, boolean preventive) {
    }

    private record RouteUse(IdentifiedRoute edge, BigDecimal end, boolean cargo) {
    }
}
