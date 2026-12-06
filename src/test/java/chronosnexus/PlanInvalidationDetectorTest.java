package chronosnexus;

import java.util.List;
import java.util.Map;

import chronosnexus.Event.InventoryOwner;
import chronosnexus.ResourceAllocator.Site;
import chronosnexus.ResourceAllocator.StockPoint;
import org.junit.jupiter.api.Test;

import static chronosnexus.PlanInvalidationDetector.Reason.*;
import static chronosnexus.PlanInvalidationDetector.Status.*;
import static chronosnexus.ResourceType.FOOD;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlanInvalidationDetectorTest {
    private final GalaxyGraph graph = new GalaxyGraph();
    private final Planet aster = new Planet("Aster");
    private final Planet borealis = new Planet("Borealis");
    private final Planet cygnus = new Planet("Cygnus");
    private final Planet draco = new Planet("Draco");

    @Test
    void blocksAndRestoresDirectAndIndirectDecisionsWithoutTouchingOthers() {
        long closed = route(aster, borealis, 8, 3);
        route(borealis, cygnus, 10, 3);
        route(draco, cygnus, 10, 3);
        var fleet = List.of(ship("alpha", aster), ship("beta", draco));
        var missions = List.of(mission("first", aster, borealis, 3, 10, 15),
                mission("second", borealis, cygnus, 3, 5, 15), mission("independent", draco, cygnus, 3, 1, 15));
        var schedule = new MissionScheduler(graph).schedule(missions, fleet, 5);
        assertEquals(3, schedule.scheduled().size());
        var state = new EventProcessor(graph, fleet, missions, List.of(), 0);
        var detector = new PlanInvalidationDetector(schedule);
        assertTrue(detector.assess(state).stream().allMatch(assessment -> assessment.status() == UNAFFECTED));
        assertEquals("first", detector.dependencies().get(1).previousMissionId().orElseThrow());

        state.apply(new Event(1, 1, new Event.RouteAvailabilityChanged(closed, false)));
        var blocked = detector.assess(state);
        assertEquals(List.of(ROUTE_BLOCKED, PREVIOUS_MISSION_INVALID, NONE),
                blocked.stream().map(PlanInvalidationDetector.Assessment::reason).toList());
        assertEquals(Long.toString(closed), blocked.getFirst().detail());
        assertEquals(UNAFFECTED, blocked.getLast().status());

        state.apply(new Event(2, 0, new Event.RouteAvailabilityChanged(closed, true)));
        assertTrue(detector.assess(state).stream().allMatch(assessment -> assessment.status() == UNAFFECTED));
        state.apply(new Event(3, 1, new Event.SpacecraftAvailabilityChanged("alpha", false, 8)));
        assertEquals(SPACECRAFT_UNAVAILABLE, detector.assess(state).getFirst().reason());
    }

    @Test
    void distinguishesInfeasibleDeadlinesFromFeasibleChangesAndIgnoresUnrelatedEvents() {
        long used = route(aster, borealis, 10, 3);
        long unused = route(cygnus, draco, 10, 1);
        var fleet = List.of(ship("S", aster));
        var mission = mission("M", aster, borealis, 3, 2, 20);
        var state = new EventProcessor(graph, fleet, List.of(mission), List.of(), 0);
        var detector = new PlanInvalidationDetector(new MissionScheduler(graph).schedule(List.of(mission), fleet, 5));

        state.apply(new Event(0, 0, new Event.RouteRiskChanged(unused, 0.5)));
        assertEquals(UNAFFECTED, detector.assess(state).getFirst().status());
        state.apply(new Event(1, 0, new Event.RouteRiskChanged(used, 0.9)));
        assertEquals(REVIEW, detector.assess(state).getFirst().status());
        assertEquals(ROUTE_RISK_CHANGED, detector.assess(state).getFirst().reason());
        state.apply(new Event(2, 0, new Event.MissionTermsChanged("M", 6, 9)));
        assertEquals(MISSION_TERMS_CHANGED, detector.assess(state).getFirst().reason());
        state.apply(new Event(3, 0, new Event.MissionTermsChanged("M", 6, 7)));
        assertEquals(INVALID, detector.assess(state).getFirst().status());
        assertEquals(DEADLINE_CHANGED, detector.assess(state).getFirst().reason());
        state.apply(new Event(4, 0, new Event.MissionStatusChanged("M", Mission.Status.CANCELLED)));
        assertEquals(MISSION_TERMINATED, detector.assess(state).getFirst().reason());
    }

    @Test
    void replaysSharedCapacityAndPreservesTheEarlierAcceptedReservation() {
        long shared = route(aster, borealis, 10, 3);
        var fleet = List.of(ship("alpha", aster), ship("beta", aster));
        var missions = List.of(mission("high", aster, borealis, 4, 2, 15),
                mission("low", aster, borealis, 4, 1, 15));
        var state = new EventProcessor(graph, fleet, missions, List.of(), 0);
        var detector = new PlanInvalidationDetector(new MissionScheduler(graph).schedule(missions, fleet, 4));
        assertEquals(2, detector.dependencies().size());

        state.apply(new Event(1, 0, new Event.RouteCapacityChanged(shared, 6)));
        assertEquals(UNAFFECTED, detector.assess(state).getFirst().status());
        assertEquals(ROUTE_CAPACITY_EXCEEDED, detector.assess(state).getLast().reason());
    }

    @Test
    void replaysSharedStockAfterAnObservation() {
        route(aster, borealis, 10, 1);
        route(aster, cygnus, 10, 1);
        var stock = new StockPoint(site(aster), Map.of(FOOD, new ResourceInventory(8, 8, 0, 0, 1)));
        var stocks = List.of(stock,
                new StockPoint(site(borealis), Map.of(FOOD, new ResourceInventory(1, 10, 0, 5, 1))),
                new StockPoint(site(cygnus), Map.of(FOOD, new ResourceInventory(1, 10, 0, 5, 1))));
        var fleet = List.of(ship("alpha", aster), ship("beta", aster));
        var plan = new PreventiveSupplyPlanner(graph).plan(stocks, List.of(FOOD), fleet, 0, 1);
        var missions = plan.candidates().stream().map(PreventiveSupplyPlanner.SupplyCandidate::mission).toList();
        var state = new EventProcessor(graph, fleet, missions, stocks, 0);
        var detector = new PlanInvalidationDetector(plan);
        assertEquals(2, detector.dependencies().size());
        assertTrue(detector.assess(state).stream().allMatch(assessment -> assessment.status() == UNAFFECTED));

        state.apply(new Event(0, 1, new Event.ResourceInventoryChanged(aster, InventoryOwner.PLANET, FOOD,
                new ResourceInventory(6, 8, 0, 0, 1))));

        assertEquals(UNAFFECTED, detector.assess(state).getFirst().status());
        assertEquals(INVENTORY_RESERVATION_FAILED, detector.assess(state).getLast().reason());
        assertEquals(8, stock.resources().get(FOOD).stock());
    }

    @Test
    void closingAnAlreadyTraversedSegmentDoesNotInvalidateTheRemainingTrip() {
        long traversed = route(aster, borealis, 10, 2);
        route(borealis, cygnus, 10, 5);
        var fleet = List.of(ship("S", aster));
        var mission = mission("M", aster, cygnus, 3, 2, 20);
        var state = new EventProcessor(graph, fleet, List.of(mission), List.of(), 0);
        var detector = new PlanInvalidationDetector(new MissionScheduler(graph).schedule(List.of(mission), fleet, 0));

        state.apply(new Event(3, 1, new Event.RouteAvailabilityChanged(traversed, false)));

        assertEquals(UNAFFECTED, detector.assess(state).getFirst().status());
    }

    @Test
    void anElapsedArrivalNeedsCompletionBeforeItCanSupportTheNextMission() {
        route(aster, borealis, 10, 2);
        route(borealis, cygnus, 10, 4);
        var fleet = List.of(ship("S", aster));
        var missions = List.of(mission("first", aster, borealis, 1, 2, 15),
                mission("next", borealis, cygnus, 1, 1, 15));
        var state = new EventProcessor(graph, fleet, missions, List.of(), 0);
        var detector = new PlanInvalidationDetector(new MissionScheduler(graph).schedule(missions, fleet, 0));

        state.apply(new Event(3, 0, new Event.PopulationChanged(aster, 10)));
        assertEquals(MISSED_ARRIVAL, detector.assess(state).getFirst().reason());
        assertEquals(PREVIOUS_MISSION_INVALID, detector.assess(state).getLast().reason());

        state.apply(new Event(3, 0, new Event.MissionStatusChanged("first", Mission.Status.SCHEDULED)));
        state.apply(new Event(3, 0, new Event.MissionStatusChanged("first", Mission.Status.IN_PROGRESS)));
        state.apply(new Event(3, 0, new Event.MissionStatusChanged("first", Mission.Status.COMPLETED)));
        assertEquals(ELAPSED, detector.assess(state).getFirst().status());
        assertEquals(UNAFFECTED, detector.assess(state).getLast().status());
    }

    private long route(Planet from, Planet to, int capacity, int time) {
        return graph.addRoute(new Route(from, to, 1, time, time, time, 0, 0, capacity, 0, true));
    }

    private static Site site(Planet location) {
        return new Site(location, InventoryOwner.PLANET);
    }

    private static Spacecraft ship(String id, Planet location) {
        return new Spacecraft(id, location, 10, 10, 10, 10, 1, 0, 0, true);
    }

    private static Mission mission(String id, Planet from, Planet to, long amount, int priority, long deadline) {
        return new Mission(id, Mission.Type.RESUPPLY, from, to, FOOD, amount, priority, 1, deadline,
                new Mission.Requirements(0, 0, 0), Mission.Status.PENDING);
    }
}
