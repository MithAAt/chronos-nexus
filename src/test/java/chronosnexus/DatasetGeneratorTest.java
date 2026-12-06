package chronosnexus;

import java.util.HashSet;
import java.util.List;

import chronosnexus.DatasetGenerator.Size;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DatasetGeneratorTest {
    private final DatasetGenerator generator = new DatasetGenerator();

    @Test
    void sizePresetsMatchAcademicCounts() {
        assertEquals(List.of(100, 1_000, 10_000, 100_000), List.of(Size.values()).stream().map(Size::planets).toList());
        assertEquals(List.of(500, 10_000, 100_000, 1_000_000), List.of(Size.values()).stream().map(Size::routes).toList());
        assertEquals(List.of(50, 500, 5_000, 50_000), List.of(Size.values()).stream().map(Size::missions).toList());
    }

    @ParameterizedTest
    @EnumSource(value = Size.class, names = {"SMALL", "MEDIUM"})
    void generatesExactCountsUniqueEdgesAndValidReferences(Size size) {
        var dataset = generator.generate(size, 2026, 2);
        var scenario = dataset.scenario();
        var graph = scenario.graph();
        var planets = graph.getPlanets();
        assertEquals(size.planets(), planets.size());
        assertEquals(size.missions(), scenario.orders().size());
        assertEquals(size.planets(), scenario.stocks().size());
        var ids = new HashSet<Long>();
        for (Planet source : planets) {
            var targets = new HashSet<Planet>();
            for (var edge : graph.getOutgoingIdentifiedRoutes(source)) {
                assertTrue(ids.add(edge.id()));
                assertEquals(source, edge.route().source());
                assertTrue(planets.contains(edge.route().destination()));
                assertNotEquals(source, edge.route().destination());
                assertTrue(targets.add(edge.route().destination()));
            }
        }
        assertEquals(size.routes(), ids.size());
        var missions = scenario.orders().stream().map(CivilizationOptimizer.MissionOrder::mission).toList();
        assertEquals(size.missions(), missions.stream().map(Mission::id).distinct().count());
        assertTrue(missions.stream().allMatch(m -> planets.contains(m.origin()) && planets.contains(m.destination())));
        assertEquals(scenario.fleet().size(), scenario.fleet().stream().map(Spacecraft::id).distinct().count());
        assertTrue(scenario.fleet().stream().allMatch(s -> planets.contains(s.location())));
        var state = new EventProcessor(graph, scenario.fleet(), missions, scenario.stocks(), scenario.startHour());
        assertTrue(state.process(dataset.events()).stream().allMatch(EventProcessor.Outcome::applied));
    }

    @Test
    void identicalSeedReproducesGraphAttributesAndScenario() {
        var first = generator.generate(Size.SMALL, 2026, 3);
        var second = generator.generate(Size.SMALL, 2026, 3);
        var different = generator.generate(Size.SMALL, 2027, 3);
        assertEquals(first.scenario().stocks(), second.scenario().stocks());
        assertEquals(first.scenario().orders(), second.scenario().orders());
        assertEquals(first.scenario().fleet(), second.scenario().fleet());
        assertEquals(first.scenario().investments(), second.scenario().investments());
        assertEquals(first.events(), second.events());
        var a = List.copyOf(first.scenario().graph().getPlanets());
        var b = List.copyOf(second.scenario().graph().getPlanets());
        assertEquals(a, b);
        for (int i = 0; i < a.size(); i++) {
            assertEquals(a.get(i).toString(), b.get(i).toString());
            assertEquals(first.scenario().graph().getOutgoingIdentifiedRoutes(a.get(i)),
                    second.scenario().graph().getOutgoingIdentifiedRoutes(b.get(i)));
        }
        assertNotEquals(a.getFirst().position(), different.scenario().graph().getPlanets().iterator().next().position());
    }

    @Test
    void includesShortagesCompetingMissionsAndAnAlternateRoute() {
        var dataset = generator.generate(Size.SMALL, 10, 4);
        var scenario = dataset.scenario();
        assertTrue(scenario.stocks().stream().anyMatch(stock -> StockForecaster.forecast(
                stock.resources().get(ResourceType.FOOD), scenario.horizonDays()).unmetDemand().signum() > 0));
        assertTrue(scenario.orders().stream().filter(order -> order.mission().cargoAmount() > 0).count()
                > scenario.fleet().size());
        var mission = scenario.orders().getFirst().mission();
        scenario.graph().setRouteAvailability(1, false);
        assertTrue(new RoutePlanner(scenario.graph()).shortestRoute(mission.origin(), mission.destination()).isPresent());
        assertThrows(IllegalArgumentException.class, () -> generator.generate(Size.SMALL, 10, 0));
    }

    @Test
    void budgetsAreFixedAndBoundEveryPreset() {
        assertEquals(new DatasetBenchmark.Budget(512, 60), DatasetBenchmark.Budget.forSize(Size.SMALL));
        assertEquals(new DatasetBenchmark.Budget(768, 120), DatasetBenchmark.Budget.forSize(Size.MEDIUM));
        assertEquals(new DatasetBenchmark.Budget(1024, 180), DatasetBenchmark.Budget.forSize(Size.LARGE));
        assertEquals(new DatasetBenchmark.Budget(2048, 240), DatasetBenchmark.Budget.forSize(Size.EXTREME));
    }
}
