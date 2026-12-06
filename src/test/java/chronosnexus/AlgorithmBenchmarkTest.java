package chronosnexus;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AlgorithmBenchmarkTest {
    @Test
    void bothFrontiersMatchProductionIncludingBlockedAndUnreachableCases() {
        var graph = new DatasetGenerator().generate(DatasetGenerator.Size.SMALL, 2026, 1).scenario().graph();
        graph.setRouteAvailability(1, false);
        var isolated = new Planet("Isolated");
        graph.addPlanet(isolated);
        var fixture = AlgorithmBenchmark.routingFixture(graph);
        var production = new RoutePlanner(graph);
        for (var query : AlgorithmBenchmark.queries(fixture.planets().size())) {
            var expected = production.shortestRoute(fixture.planets().get(query.from()), fixture.planets().get(query.to()))
                    .map(RoutePlanner.Itinerary::totalDistance).orElse(Long.MAX_VALUE);
            var heap = AlgorithmBenchmark.distance(fixture.edges(), query, true);
            var scan = AlgorithmBenchmark.distance(fixture.edges(), query, false);
            assertEquals(expected, heap.cost());
            assertEquals(expected, scan.cost());
            assertEquals(heap.settled(), scan.settled());
        }
        var unreachable = new AlgorithmBenchmark.Query(0, fixture.planets().size() - 1);
        assertEquals(Long.MAX_VALUE, AlgorithmBenchmark.distance(fixture.edges(), unreachable, true).cost());
        assertEquals(Long.MAX_VALUE, AlgorithmBenchmark.distance(fixture.edges(), unreachable, false).cost());
    }

    @Test
    void bothKnapsackVariantsMatchProductionAndPruningReducesWork() {
        var scenario = new DatasetGenerator().generate(DatasetGenerator.Size.SMALL, 2026, 1).scenario();
        var production = new InfrastructureOptimizer(scenario.graph()).optimize(scenario.investments(), 40);
        var pruned = AlgorithmBenchmark.knapsack(scenario.investments(), 40, true);
        var unpruned = AlgorithmBenchmark.knapsack(scenario.investments(), 40, false);
        assertEquals(production.totalBenefit().toString(), pruned.quality());
        assertEquals(production.totalBenefit().toString(), unpruned.quality());
        assertEquals(Long.toString(production.totalCost()), pruned.secondary());
        assertEquals(Long.toString(production.totalCost()), unpruned.secondary());
        assertTrue(pruned.work() < unpruned.work());
    }
}
