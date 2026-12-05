package chronosnexus;

import java.util.Map;

/** Reproducible synthetic data for the resource model and future allocation tests. */
record SyntheticResourceScenario(GalaxyGraph graph, Planet aster, Colony colony, SpaceStation station) {
    static SyntheticResourceScenario create() {
        Planet aster = new Planet("Aster", 12_000,
                Map.of(ResourceType.FOOD, new ResourceInventory(1_000, 2_000, 160, 100, 0.8),
                       ResourceType.WATER, new ResourceInventory(600, 900, 50, 40, 0.9)),
                0.7, 0.5, 0.85, new GalaxyPosition(1, 2, 3));
        Planet colonyLocation = new Planet("Orion Colony", 0, Map.of(), 0, 0, 0,
                new GalaxyPosition(3, 2, 3));
        Colony colony = new Colony(colonyLocation, 800,
                Map.of(ResourceType.FOOD, new ResourceInventory(200, 500, 15, 40, 1)));
        Planet stationLocation = new Planet("Transit Station", 0, Map.of(), 0, 0, 0,
                new GalaxyPosition(2, 2, 3));
        SpaceStation station = new SpaceStation(stationLocation,
                Map.of(ResourceType.FUEL, new ResourceInventory(500, 750, 20, 10, 0.6)));

        GalaxyGraph graph = new GalaxyGraph();
        graph.addRoute(new Route(aster, station.location(), 2, 1, 1, 2, 3, 0.05, 100, 0.01, true));
        graph.addRoute(new Route(station.location(), colony.location(), 3, 2, 1, 3, 4, 0.05, 100, 0.01, true));
        graph.addRoute(new Route(aster, colony.location(), 9, 1, 1, 2, 20, 0.2, 90, 0.05, true));
        return new SyntheticResourceScenario(graph, aster, colony, station);
    }
}
