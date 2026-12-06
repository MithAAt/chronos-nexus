package chronosnexus;

import java.util.List;
import java.util.Map;

import chronosnexus.Event.InventoryOwner;
import chronosnexus.ResourceAllocator.Site;
import chronosnexus.ResourceAllocator.StockPoint;

final class ReplanningScenarios {
    private ReplanningScenarios() {
    }

    static Fixture local() {
        var graph = new GalaxyGraph();
        var aster = new Planet("Aster");
        var borealis = new Planet("Borealis");
        var cygnus = new Planet("Cygnus");
        var transit = new Planet("Transit");
        var draco = new Planet("Draco");
        var elara = new Planet("Elara");
        long closed = route(graph, aster, borealis, 2, 10);
        route(graph, aster, transit, 2, 10);
        route(graph, transit, borealis, 2, 10);
        route(graph, borealis, cygnus, 1, 10);
        route(graph, draco, elara, 1, 10);
        var fleet = List.of(ship("alpha", aster, 8, 20), ship("beta", draco, 8, 20));
        var missions = List.of(mission("first", aster, borealis, 2, 10),
                mission("next", borealis, cygnus, 2, 8), mission("independent", draco, elara, 2, 3));
        return fixture(graph, fleet, missions, new Event(1, 1, new Event.RouteAvailabilityChanged(closed, false)));
    }

    static Fixture capacity() {
        var graph = new GalaxyGraph();
        var aster = new Planet("Aster");
        var borealis = new Planet("Borealis");
        long closed = route(graph, aster, borealis, 1, 4);
        route(graph, aster, borealis, 2, 4);
        var fleet = List.of(ship("alpha", aster, 8, 20), ship("beta", aster, 8, 20));
        var missions = List.of(mission("high", aster, borealis, 4, 9),
                mission("low", aster, borealis, 4, 2));
        return fixture(graph, fleet, missions, new Event(1, 1, new Event.RouteAvailabilityChanged(closed, false)));
    }

    static Fixture opportunity() {
        var graph = new GalaxyGraph();
        var aster = new Planet("Aster");
        var borealis = new Planet("Borealis");
        route(graph, aster, borealis, 6, 10);
        long shortcut = route(graph, aster, borealis, 1, 10);
        graph.setRouteAvailability(shortcut, false);
        var fleet = List.of(ship("ship", aster, 8, 20));
        var missions = List.of(mission("M", aster, borealis, 2, 9));
        return fixture(graph, fleet, missions, new Event(1, 0, new Event.RouteAvailabilityChanged(shortcut, true)));
    }

    static Fixture inventory() {
        var graph = new GalaxyGraph();
        var aster = new Planet("Aster");
        var borealis = new Planet("Borealis");
        route(graph, aster, borealis, 1, 10);
        var fleet = List.of(ship("ship", aster, 0, 20));
        var stocks = List.of(new StockPoint(new Site(aster, InventoryOwner.PLANET),
                        Map.of(ResourceType.FOOD, new ResourceInventory(8, 8, 0, 0, 0))),
                new StockPoint(new Site(borealis, InventoryOwner.PLANET),
                        Map.of(ResourceType.FOOD, new ResourceInventory(1, 10, 0, 5, 1))));
        var plan = new PreventiveSupplyPlanner(graph).plan(stocks, List.of(ResourceType.FOOD), fleet, 0, 1);
        var missions = plan.candidates().stream().map(PreventiveSupplyPlanner.SupplyCandidate::mission).toList();
        var state = new EventProcessor(graph, fleet, missions, stocks, 0);
        var event = new Event(0, 1, new Event.ResourceInventoryChanged(aster, InventoryOwner.PLANET,
                ResourceType.FOOD, new ResourceInventory(2, 8, 0, 0, 0)));
        return new Fixture(new IncrementalReplanner(state, plan, 1), plan.schedule(), event);
    }

    private static Fixture fixture(GalaxyGraph graph, List<Spacecraft> fleet, List<Mission> missions, Event event) {
        var initial = new MissionScheduler(graph).schedule(missions, fleet, 0);
        var state = new EventProcessor(graph, fleet, missions, List.of(), 0);
        return new Fixture(new IncrementalReplanner(state, initial), initial, event);
    }

    static long route(GalaxyGraph graph, Planet from, Planet to, int time, int capacity) {
        return graph.addRoute(new Route(from, to, 1, time, time, time, 1, 0, capacity, 0, true));
    }

    static Spacecraft ship(String id, Planet location, int available, double fuel) {
        return new Spacecraft(id, location, 10, fuel, fuel, 10, 1, 2, available, true);
    }

    static Mission mission(String id, Planet from, Planet to, long cargo, int priority) {
        return new Mission(id, Mission.Type.RESUPPLY, from, to, ResourceType.FOOD, cargo, priority,
                1, 30, new Mission.Requirements(0, 0, 0), Mission.Status.PENDING);
    }

    record Fixture(IncrementalReplanner replanner, MissionScheduler.Schedule initial, Event event) {
    }
}
