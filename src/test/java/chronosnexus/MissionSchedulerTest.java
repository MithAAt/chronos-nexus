package chronosnexus;

import java.util.List;

import org.junit.jupiter.api.Test;

import static chronosnexus.MissionScheduler.Reason.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MissionSchedulerTest {
    private final GalaxyGraph graph = new GalaxyGraph();
    private final Planet aster = new Planet("Aster");
    private final Planet borealis = new Planet("Borealis");
    private final Planet cygnus = new Planet("Cygnus");

    @Test
    void includesRepositioningAndDoesNotOverlapAssignments() {
        long reposition = route(cygnus, aster, 1, 3, 0, 1);
        long firstLeg = route(aster, borealis, 4, 1, 10, 2);
        long secondLeg = route(borealis, cygnus, 2, 1, 10, 3);
        Mission first = mission("first", aster, borealis, 2, 3, 6);
        Mission second = mission("second", borealis, cygnus, 2, 1, 8);
        var result = new MissionScheduler(graph).schedule(List.of(second, first),
                List.of(ship("ship", cygnus, 10, 10, 2, 1, true)), 0);

        assertTrue(result.unscheduled().isEmpty());
        var start = result.scheduled().getFirst();
        var next = result.scheduled().getLast();
        assertEquals("ship", start.spacecraftId());
        assertEquals(reposition, start.reposition().segments().getFirst().id());
        assertEquals(firstLeg, start.delivery().segments().getFirst().id());
        assertEquals(1, start.repositionDepartureHour());
        assertEquals(4, start.departureHour());
        assertEquals(6, start.arrivalHour());
        assertEquals(start.arrivalHour(), next.repositionDepartureHour());
        assertEquals(secondLeg, next.delivery().segments().getFirst().id());
        assertEquals(7, next.arrivalHour());
    }

    @Test
    void deadlineBreaksPriorityTiesAndGreedyCanLoseAgainstEnumeratedOrders() {
        route(aster, borealis, 1, 1, 10, 0);
        route(borealis, aster, 1, 1, 10, 0);
        var scheduler = new MissionScheduler(graph);
        var fleet = List.of(ship("ship", aster, 10, 10, 1, 0, true));
        var late = mission("flexible", aster, borealis, 1, 2, 4);
        var urgent = mission("urgent", aster, borealis, 1, 1, 1);
        var greedy = scheduler.schedule(List.of(urgent, late), fleet, 0);
        assertEquals("flexible", greedy.scheduled().getFirst().mission().id());
        assertEquals(DEADLINE, greedy.unscheduled().getFirst().reason());

        var tied = scheduler.schedule(List.of(urgent, mission("flexible", aster, borealis, 1, 1, 4)), fleet, 0);
        assertEquals("urgent", tied.scheduled().getFirst().mission().id());
        int optimum = 0;
        for (var order : List.of(List.of(late, urgent), List.of(urgent, late))) {
            var first = order.getFirst();
            var second = order.getLast();
            var result = scheduler.schedule(List.of(
                    mission(first.id(), aster, borealis, 1, 2, first.deadlineHour()),
                    mission(second.id(), aster, borealis, 1, 1, second.deadlineHour())), fleet, 0);
            optimum = Math.max(optimum, result.scheduled().size());
        }
        assertEquals(1, greedy.scheduled().size());
        assertEquals(2, optimum);
    }

    @Test
    void fallsBackToFuelEfficientRouteAndDebitsProjectedFuel() {
        route(aster, borealis, 2, 1, 10, 9);
        long economical = route(aster, borealis, 2, 3, 10, 3);
        route(borealis, aster, 2, 1, 10, 3);
        var fleet = List.of(ship("ship", aster, 10, 5, 2, 0, true));
        var result = new MissionScheduler(graph).schedule(List.of(
                mission("first", aster, borealis, 2, 2, 5),
                mission("return", borealis, aster, 2, 1, 9)), fleet, 0);

        assertEquals(economical, result.scheduled().getFirst().delivery().segments().getFirst().id());
        assertEquals(3, result.scheduled().getFirst().fuelUsed().longValueExact());
        assertEquals(INSUFFICIENT_FUEL, result.unscheduled().getFirst().reason());
        assertEquals(5, fleet.getFirst().currentFuel());
    }

    @Test
    void sharesCargoBudgetAcrossShipsAndSkipsBlockedParallelRoute() {
        long blocked = route(aster, borealis, 1, 1, 100, 0);
        graph.setRouteAvailability(blocked, false);
        long open = route(aster, borealis, 2, 2, 5, 0);
        var result = new MissionScheduler(graph).schedule(List.of(
                mission("first", aster, borealis, 3, 2, 5),
                mission("second", aster, borealis, 3, 1, 5)),
                List.of(ship("alpha", aster, 4, 5, 2, 0, true),
                        ship("beta", aster, 4, 5, 2, 0, true)), 0);

        assertEquals(1, result.scheduled().size());
        assertEquals(open, result.scheduled().getFirst().delivery().segments().getFirst().id());
        assertEquals("alpha", result.scheduled().getFirst().spacecraftId());
        assertEquals(NO_ROUTE_WITH_CAPACITY, result.unscheduled().getFirst().reason());
    }

    @Test
    void distinguishesUnavailableShipCapabilityAndDepartureFuel() {
        route(aster, borealis, 1, 1, 10, 1);
        var job = new Mission("required", Mission.Type.RESUPPLY, aster, borealis, ResourceType.FOOD,
                3, 1, 1, 7, new Mission.Requirements(2, 0.95, 4), Mission.Status.PENDING);
        var scheduler = new MissionScheduler(graph);

        assertEquals(NO_OPERATIONAL_SPACECRAFT,
                scheduler.schedule(List.of(job), List.of(ship("s", aster, 5, 5, 2, 0, false)), 0)
                        .unscheduled().getFirst().reason());
        assertEquals(INSUFFICIENT_CARGO_OR_CAPABILITY,
                scheduler.schedule(List.of(job), List.of(ship("s", aster, 2, 5, 2, 0, true)), 0)
                        .unscheduled().getFirst().reason());
        assertEquals(INSUFFICIENT_FUEL,
                scheduler.schedule(List.of(job), List.of(ship("s", aster, 5, 3, 2, 0, true)), 0)
                        .unscheduled().getFirst().reason());
        assertEquals(DEADLINE,
                scheduler.schedule(List.of(job), List.of(ship("s", aster, 5, 5, 2, 8, true)), 0)
                        .unscheduled().getFirst().reason());
    }

    private long route(Planet from, Planet to, int distance, int time, int capacity, double fuel) {
        return graph.addRoute(new Route(from, to, distance, time, time, time, fuel, 0, capacity, 0, true));
    }

    private static Spacecraft ship(String id, Planet at, long capacity, double fuel, double speed,
                                   long available, boolean operational) {
        return new Spacecraft(id, at, capacity, fuel, fuel, speed, 1, 0, available, operational);
    }

    private static Mission mission(String id, Planet from, Planet to, long cargo, int priority, long deadline) {
        return new Mission(id, Mission.Type.RESUPPLY, from, to, ResourceType.FOOD, cargo, priority,
                1, deadline, new Mission.Requirements(0, 0, 0), Mission.Status.PENDING);
    }
}
