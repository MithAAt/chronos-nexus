package chronosnexus;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import chronosnexus.EventProcessor.InventoryKey;
import chronosnexus.MissionScheduler.Job;
import chronosnexus.MissionScheduler.Schedule;
import chronosnexus.MissionScheduler.ScheduledMission;
import chronosnexus.PlanInvalidationDetector.Assessment;
import chronosnexus.PlanInvalidationDetector.Status;
import chronosnexus.StockReservations.Transfer;

/** Repairs one current schedule after each externally observed event. */
public final class IncrementalReplanner {
    private final EventProcessor state;
    private final MissionScheduler scheduler;
    private final Map<String, Transfer> transfers;
    private final int horizonDays;
    private final Map<String, String> stranded = new HashMap<>();
    private Schedule current;
    private PlanInvalidationDetector detector;
    private ReplanningIndex index;

    public IncrementalReplanner(EventProcessor state, Schedule initial) {
        this(state, initial, Map.of(), 0);
    }

    public IncrementalReplanner(EventProcessor state, PreventiveSupplyPlanner.Plan initial, int horizonDays) {
        this(state, initial.schedule(), PlanInvalidationDetector.transfers(initial), horizonDays);
    }

    private IncrementalReplanner(EventProcessor state, Schedule initial, Map<String, Transfer> transfers,
                                 int horizonDays) {
        this.state = Objects.requireNonNull(state, "state");
        if (horizonDays < 0) {
            throw new IllegalArgumentException("Horizon must be nonnegative");
        }
        this.scheduler = new MissionScheduler(state.graph());
        this.transfers = Map.copyOf(transfers);
        this.horizonDays = horizonDays;
        accept(initial);
    }

    public Result replan(Event event) {
        return replan(event, false);
    }

    /** Baseline which releases all future assignments and uses the same constrained scheduler. */
    public Result replanFully(Event event) {
        return replan(event, true);
    }

    private Result replan(Event event, boolean full) {
        long started = System.nanoTime();
        state.apply(event);
        Set<String> direct = index.directlyAffected(event.change());
        List<Assessment> validity = detector.assess(state);
        Set<String> invalid = new HashSet<>();
        for (Assessment assessment : validity) {
            if (assessment.status() == Status.INVALID) {
                invalid.add(assessment.missionId());
            }
        }
        Set<String> affected = index.propagate(invalid);
        Set<String> indirect = new HashSet<>(affected);
        indirect.removeAll(direct);

        List<ScheduledMission> mandatory = new ArrayList<>();
        List<ScheduledMission> retained = new ArrayList<>();
        for (ScheduledMission assignment : current.scheduled()) {
            String id = assignment.mission().id();
            Mission mission = state.mission(id);
            boolean startedTrip = assignment.repositionDepartureHour() < state.hour()
                    || mission.status() == Mission.Status.IN_PROGRESS;
            if (mission.status() == Mission.Status.COMPLETED || startedTrip && !invalid.contains(id)) {
                mandatory.add(assignment);
            } else if (startedTrip) {
                stranded.put(id, assignment.spacecraftId());
            } else if (!affected.contains(id)) {
                retained.add(assignment);
            }
        }

        Set<String> interruptedIds = Set.copyOf(stranded.keySet());
        Set<String> blockedShips = Set.copyOf(stranded.values());
        Set<String> expected = new HashSet<>();
        for (ScheduledMission assignment : current.scheduled()) {
            String id = assignment.mission().id();
            if (!interruptedIds.contains(id) && isSchedulable(state.mission(id))) {
                expected.add(id);
            }
        }

        List<ScheduledMission> fixed = new ArrayList<>(mandatory);
        if (!full) {
            fixed.addAll(retained);
        }
        Attempt attempt = schedule(fixed, blockedShips, interruptedIds);
        int recalculated = attempt.jobCount();
        Mode mode = full ? Mode.FULL : Mode.INCREMENTAL;
        boolean valid = valid(attempt.schedule());
        boolean lostPreviouslyScheduled = !scheduledIds(attempt.schedule().scheduled()).containsAll(expected);
        if (!full && (!valid || lostPreviouslyScheduled)) {
            fixed = mandatory;
            attempt = schedule(fixed, blockedShips, interruptedIds);
            recalculated += attempt.jobCount();
            valid = valid(attempt.schedule());
            mode = Mode.FALLBACK_FULL;
        }
        if (!valid) {
            throw new IllegalStateException("The replanned schedule failed reservation validation");
        }
        accept(attempt.schedule());
        var metrics = metrics(recalculated, fixed.size(), current, started);
        return new Result(current, mode, direct, indirect, interruptedIds.stream().sorted().toList(), metrics);
    }

    private Attempt schedule(List<ScheduledMission> fixed, Set<String> blockedShips, Set<String> interrupted) {
        Set<String> locked = scheduledIds(fixed);
        List<Job> jobs = new ArrayList<>();
        for (Mission mission : state.missionsSnapshot()) {
            if (isSchedulable(mission) && !locked.contains(mission.id()) && !interrupted.contains(mission.id())) {
                jobs.add(new Job(pending(mission), Optional.ofNullable(transfers.get(mission.id()))));
            }
        }
        var fleet = state.fleetSnapshot().stream().filter(ship -> !blockedShips.contains(ship.id())).toList();
        var stocks = StockReservations.fromObservations(state.inventorySnapshots());
        return new Attempt(scheduler.scheduleJobs(jobs, fleet, state.hour(), stocks, fixed, transfers), jobs.size());
    }

    private boolean valid(Schedule schedule) {
        return new PlanInvalidationDetector(schedule, transfers).assess(state).stream()
                .noneMatch(assessment -> assessment.status() == Status.INVALID);
    }

    private void accept(Schedule schedule) {
        current = schedule;
        detector = new PlanInvalidationDetector(schedule, transfers);
        index = new ReplanningIndex(detector.dependencies());
    }

    private Metrics metrics(int recalculated, int reused, Schedule schedule, long started) {
        long priority = 0;
        BigDecimal cost = BigDecimal.ZERO;
        Map<InventoryKey, BigInteger> inbound = new HashMap<>();
        for (ScheduledMission assignment : schedule.scheduled()) {
            Mission mission = state.mission(assignment.mission().id());
            priority += mission.priority();
            var ship = state.spacecraft(assignment.spacecraftId());
            long duration = assignment.arrivalHour() - assignment.repositionDepartureHour();
            cost = cost.add(BigDecimal.valueOf(ship.operatingCostPerHour()).multiply(BigDecimal.valueOf(duration)));
            Transfer transfer = transfers.get(mission.id());
            if (transfer != null) {
                var key = new InventoryKey(transfer.destination(), mission.cargoType());
                var observed = state.inventory(key);
                if (assignment.arrivalHour() >= observed.observedHour()) {
                    inbound.merge(key, BigInteger.valueOf(mission.cargoAmount()), BigInteger::add);
                }
            }
        }
        BigInteger shortage = BigInteger.ZERO;
        if (horizonDays > 0) {
            for (var entry : state.inventorySnapshots().entrySet()) {
                var snapshot = entry.getValue();
                ResourceInventory stock = snapshot.inventory();
                long elapsed = state.hour() - snapshot.observedHour();
                BigInteger hours = BigInteger.valueOf(elapsed).add(BigInteger.valueOf(24L * horizonDays));
                BigInteger deficit = BigInteger.valueOf(stock.dailyConsumption() - stock.dailyProduction());
                BigInteger unmet = hours.multiply(deficit).subtract(BigInteger.valueOf(stock.stock())
                        .multiply(BigInteger.valueOf(24))).max(BigInteger.ZERO)
                        .add(BigInteger.valueOf(23)).divide(BigInteger.valueOf(24));
                shortage = shortage.add(unmet.subtract(inbound.getOrDefault(entry.getKey(), BigInteger.ZERO))
                        .max(BigInteger.ZERO));
            }
        }
        return new Metrics(recalculated, reused, schedule.scheduled().size(), priority, cost, shortage,
                System.nanoTime() - started);
    }

    private static boolean isSchedulable(Mission mission) {
        return mission.status() == Mission.Status.PENDING || mission.status() == Mission.Status.SCHEDULED;
    }

    private static Mission pending(Mission mission) {
        return mission.status() == Mission.Status.PENDING ? mission : new Mission(mission.id(), mission.type(),
                mission.origin(), mission.destination(), mission.cargoType(), mission.cargoAmount(),
                mission.priority(), mission.importance(), mission.deadlineHour(), mission.requirements(),
                Mission.Status.PENDING);
    }

    private static Set<String> scheduledIds(List<ScheduledMission> assignments) {
        Set<String> ids = new HashSet<>();
        for (ScheduledMission assignment : assignments) {
            ids.add(assignment.mission().id());
        }
        return ids;
    }

    public enum Mode {
        INCREMENTAL, FALLBACK_FULL, FULL
    }

    public record Metrics(int recalculated, int reused, int feasible, long scheduledPriority,
                          BigDecimal operatingCost, BigInteger uncoveredUnits, long elapsedNanos) {
    }

    public record Result(Schedule schedule, Mode mode, Set<String> directlyAffected, Set<String> indirectlyAffected,
                         List<String> interrupted, Metrics metrics) {
        public Result {
            directlyAffected = Set.copyOf(directlyAffected);
            indirectlyAffected = Set.copyOf(indirectlyAffected);
            interrupted = List.copyOf(interrupted);
        }
    }

    private record Attempt(Schedule schedule, int jobCount) {
    }
}
