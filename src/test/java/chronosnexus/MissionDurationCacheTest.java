package chronosnexus;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MissionDurationCacheTest {
    private final GalaxyGraph graph = new GalaxyGraph();
    private final Planet a = new Planet("A");
    private final Planet b = new Planet("B");

    @Test
    void matchesExactDecimalRoundingAtDifferentSpeedsAndForChangedWeights() {
        var cache = new MissionScheduler.SegmentTimes(16, null);
        var original = segment(11, 2.25, 10);
        var revised = segment(11, 7.01, 10);
        for (var route : List.of(original, revised)) {
            for (double speed : new double[]{0.7, 2, 2.75, 11.01}) {
                var expected = MissionScheduler.duration(route, speed);
                assertEquals(expected, cache.get(route, speed));
                assertEquals(expected, cache.get(route, speed));
            }
        }
        assertEquals(new BigDecimal("6"), cache.get(original, 2));
        assertEquals(new BigDecimal("3"), cache.get(original, 11.01));
        assertEquals(new BigDecimal("8"), cache.get(revised, 2));
    }

    @Test
    void collisionsReplaceEntriesWithoutGrowingTheTableOrReturningStaleValues() {
        var work = new MissionScheduler.CacheWork(true);
        var cache = new MissionScheduler.SegmentTimes(1, work);
        var first = segment(3, 1, 5);
        var second = segment(9, 1, 5);
        assertEquals(new BigDecimal("2"), cache.get(first, 2));
        assertEquals(new BigDecimal("2"), cache.get(first, 2));
        assertEquals(new BigDecimal("5"), cache.get(second, 2));
        assertEquals(new BigDecimal("3"), cache.get(first, 1));
        assertEquals(new BigDecimal("2"), cache.get(first, 2));
        cache.publish();
        assertEquals(1, work.hits);
        assertEquals(4, work.misses);
        assertEquals(1, work.peakSlots);
    }

    @Test
    void parallelRoutesAndDifferentShipSpeedsProduceTheSameDecisions() {
        long slowAtLowSpeed = graph.addRoute(segment(10, 1, 5));
        long shortRoute = graph.addRoute(segment(2, 2.1, 5));
        var job = mission("job", 3, 2, 10);
        var slow = comparison(List.of(job), List.of(ship("slow", 1)));
        assertEquals(shortRoute, slow.scheduled().getFirst().delivery().segments().getFirst().id());
        var fast = comparison(List.of(job), List.of(ship("slow", 1), ship("fast", 10)));
        var assignment = fast.scheduled().getFirst();
        assertEquals("fast", assignment.spacecraftId());
        assertEquals(slowAtLowSpeed, assignment.delivery().segments().getFirst().id());
        assertEquals(1, assignment.arrivalHour());
    }

    @Test
    void closingReopeningAndChangingCapacityPreserveLiveReservationChecks() {
        long first = graph.addRoute(segment(1, 1, 5));
        long alternative = graph.addRoute(segment(2, 2, 5));
        var jobs = List.of(mission("one", 3, 2, 10), mission("two", 3, 1, 10));
        var ships = List.of(ship("alpha", 2), ship("beta", 2));

        assertEquals(List.of(first, alternative), chosenRoutes(comparison(jobs, ships)));
        graph.setRouteAvailability(alternative, false);
        var blocked = comparison(jobs, ships);
        assertEquals(List.of(first), chosenRoutes(blocked));
        assertEquals(MissionScheduler.Reason.NO_ROUTE_WITH_CAPACITY, blocked.unscheduled().getFirst().reason());
        graph.setRouteAvailability(alternative, true);
        assertEquals(List.of(first, alternative), chosenRoutes(comparison(jobs, ships)));
        graph.setRouteConstraints(first, 0.5, 2);
        var constrained = comparison(jobs, ships);
        assertEquals(List.of(alternative), chosenRoutes(constrained));
        assertEquals(MissionScheduler.Reason.NO_ROUTE_WITH_CAPACITY, constrained.unscheduled().getFirst().reason());
    }

    @Test
    void integratedSchedulesAndQualityMatchAcrossFiveEvents() {
        var baseline = plans(false);
        var cached = plans(true);
        var components = List.of("hour", "schedule", "allocation", "investments", "routes", "resources",
                "projections", "feasible", "priority", "shortage", "completed", "failed", "score metrics", "score");
        for (int phase = 0; phase < baseline.size(); phase++) {
            for (int i = 0; i < components.size(); i++) {
                assertTrue(baseline.get(phase).get(i).equals(cached.get(phase).get(i)),
                        "Phase " + phase + " differs in " + components.get(i));
            }
        }
    }

    private List<List<?>> plans(boolean cached) {
        var dataset = new DatasetGenerator().generate(DatasetGenerator.Size.SMALL, 2026, 64);
        var work = new MissionScheduler.CacheWork(cached);
        MissionScheduler.measureCache(work);
        try {
            var session = new CivilizationOptimizer().optimize(dataset.scenario());
            var plans = new ArrayList<List<?>>();
            plans.add(snapshot(session.current()));
            for (Event event : dataset.events()) {
                var update = session.apply(event);
                plans.add(snapshot(update.plan()));
            }
            assertTrue(work.misses > 0);
            if (cached) {
                assertTrue(work.hits > 0);
                assertEquals(16_384, work.peakSlots);
            } else {
                assertEquals(0, work.hits);
                assertEquals(0, work.peakSlots);
            }
            return plans;
        } finally {
            MissionScheduler.stopMeasuringCache();
        }
    }

    private static List<?> snapshot(CivilizationOptimizer.Plan plan) {
        var metrics = new HashMap<>(plan.scoreMetrics());
        metrics.remove(CivilizationScore.Term.COMPUTATIONAL_COST);
        return List.of(plan.hour(), plan.schedule(), plan.initialAllocation(), plan.investments(), plan.routes(),
                plan.resources(), plan.projections(), plan.feasibleMissions(), plan.coveredPriority(),
                plan.uncoveredShortage(), plan.observedCompleted(), plan.observedFailed(), metrics, plan.score());
    }

    private MissionScheduler.Schedule comparison(List<Mission> missions, List<Spacecraft> fleet) {
        var expected = new MissionScheduler(graph, false).schedule(missions, fleet, 0);
        var actual = new MissionScheduler(graph, true).schedule(missions, fleet, 0);
        assertEquals(expected, actual);
        return actual;
    }

    private static List<Long> chosenRoutes(MissionScheduler.Schedule schedule) {
        return schedule.scheduled().stream().map(entry -> entry.delivery().segments().getFirst().id()).toList();
    }

    private Route segment(int distance, double time, int capacity) {
        return new Route(a, b, distance, time, time, time, 0, 0, capacity, 0, true);
    }

    private Spacecraft ship(String id, double speed) {
        return new Spacecraft(id, a, 5, 10, 10, speed, 1, 0, 0, true);
    }

    private Mission mission(String id, long cargo, int priority, long deadline) {
        return new Mission(id, Mission.Type.RESUPPLY, a, b, ResourceType.FOOD, cargo, priority, 1, deadline,
                new Mission.Requirements(0, 0, 0), Mission.Status.PENDING);
    }
}
