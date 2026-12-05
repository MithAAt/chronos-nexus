package chronosnexus;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResourceModelTest {
    private final GalaxyPosition origin = new GalaxyPosition(0, 0, 0);

    @Test
    void syntheticScenarioStoresAttributesAndRoutesThroughStationToColony() {
        var scenario = SyntheticResourceScenario.create();

        assertEquals(12_000, scenario.aster().population());
        assertEquals(new GalaxyPosition(1, 2, 3), scenario.aster().position());
        assertEquals(0.7, scenario.aster().technologyLevel());
        assertEquals(0.5, scenario.aster().defenseLevel());
        assertEquals(0.85, scenario.aster().strategicImportance());
        assertEquals(new ResourceInventory(1_000, 2_000, 160, 100, 0.8),
                scenario.aster().resources().get(ResourceType.FOOD));
        assertEquals(800, scenario.colony().population());
        assertEquals(40, scenario.colony().resources().get(ResourceType.FOOD).dailyConsumption());
        assertEquals(500, scenario.station().resources().get(ResourceType.FUEL).stock());

        RoutePlanner planner = new RoutePlanner(scenario.graph());
        var shortest = planner.shortestRoute(scenario.aster(), scenario.colony().location()).orElseThrow();
        assertEquals(5, shortest.totalDistance());
        assertEquals(List.of(scenario.station().location(), scenario.colony().location()),
                shortest.segments().stream().map(edge -> edge.route().destination()).toList());

        var fastest = planner.bestRoute(scenario.aster(), scenario.colony().location(),
                new RouteWeights(0, 0, 1, 0, 0)).orElseThrow();
        assertEquals(9, fastest.itinerary().totalDistance());
        assertEquals(1, fastest.itinerary().segments().size());
    }

    @Test
    void namePreservesVertexIdentityAcrossDifferentPlanetSnapshots() {
        Planet detailed = new Planet("Aster", 12_000, Map.of(), 1, 0, 1, origin);
        Planet alias = new Planet("Aster");
        Planet destination = new Planet("Borealis");
        GalaxyGraph graph = new GalaxyGraph();
        graph.addPlanet(detailed);
        graph.addRoute(new Route(alias, destination, 4));

        assertEquals(detailed, alias);
        assertEquals(detailed.hashCode(), alias.hashCode());
        assertEquals(2, graph.getPlanets().size());
        assertEquals(12_000, graph.getPlanets().iterator().next().population());
        assertEquals(4, new RoutePlanner(graph).shortestRoute(alias, destination).orElseThrow().totalDistance());
    }

    @Test
    void entityInventoriesAreImmutableSnapshots() {
        Planet location = new Planet("Aster");
        var input = new EnumMap<ResourceType, ResourceInventory>(ResourceType.class);
        var food = new ResourceInventory(5, 5, 3, 4, 1);
        input.put(ResourceType.FOOD, food);

        Planet planet = new Planet("Aster", 1, input, 0, 0, 0, origin);
        Colony colony = new Colony(location, 2, input);
        SpaceStation station = new SpaceStation(location, input);
        input.clear();

        for (var resources : List.of(planet.resources(), colony.resources(), station.resources())) {
            assertEquals(Map.of(ResourceType.FOOD, food), resources);
            assertThrows(UnsupportedOperationException.class, resources::clear);
        }
    }

    @ParameterizedTest
    @CsvSource({
            "-1, 10, 0, 0, 0",
            "0, -1, 0, 0, 0",
            "0, 10, -1, 0, 0",
            "0, 10, 0, -1, 0",
            "11, 10, 0, 0, 0",
            "0, 10, 0, 0, -0.1",
            "0, 10, 0, 0, 1.1",
            "0, 10, 0, 0, NaN"
    })
    void rejectsInvalidResourceValues(long stock, long capacity, long production, long consumption,
                                      double importance) {
        assertThrows(IllegalArgumentException.class,
                () -> new ResourceInventory(stock, capacity, production, consumption, importance));
    }

    @Test
    void validatesLocationsPopulationAndLevels() {
        Planet location = new Planet("Aster");
        assertThrows(IllegalArgumentException.class, () -> new Planet(" "));
        assertThrows(NullPointerException.class, () -> new Planet(null));
        assertThrows(IllegalArgumentException.class, () -> new Planet("Aster", -1, Map.of(), 0, 0, 0, origin));
        assertThrows(IllegalArgumentException.class, () -> new Planet("Aster", 0, Map.of(), 2, 0, 0, origin));
        assertThrows(IllegalArgumentException.class, () -> new Planet("Aster", 0, Map.of(), 0, -1, 0, origin));
        assertThrows(IllegalArgumentException.class, () -> new Planet("Aster", 0, Map.of(), 0, 0, Double.NaN, origin));
        assertThrows(NullPointerException.class, () -> new Planet("Aster", 0, Map.of(), 0, 0, 0, null));
        assertThrows(IllegalArgumentException.class, () -> new GalaxyPosition(0, Double.POSITIVE_INFINITY, 0));
        assertThrows(IllegalArgumentException.class, () -> new Colony(location, -1, Map.of()));
        assertThrows(NullPointerException.class, () -> new Colony(null, 1, Map.of()));
        assertThrows(NullPointerException.class, () -> new SpaceStation(null, Map.of()));
    }

    @Test
    void legacyPlanetConstructorUsesEmptyDefaults() {
        Planet planet = new Planet("Aster");
        assertEquals(0, planet.population());
        assertTrue(planet.resources().isEmpty());
        assertEquals(origin, planet.position());
    }
}
