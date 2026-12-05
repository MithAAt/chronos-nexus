package chronosnexus;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MultiobjectiveRoutingTest {
    private final GalaxyGraph graph = new GalaxyGraph();
    private final RoutePlanner planner = new RoutePlanner(graph);
    private final Planet aster = new Planet("Aster");
    private final Planet borealis = new Planet("Borealis");
    private final Planet cygnus = new Planet("Cygnus");

    @Test
    void medicalAndCargoProfilesChooseDifferentRoutesOnTheSameGraph() {
        long fast = graph.addRoute(new Route(aster, borealis, 12, 2, 1, 4, 20, 0.05, 100, 0.01, true));
        long efficient = graph.addRoute(new Route(aster, borealis, 8, 8, 6, 10, 4, 0.20, 100, 0.05, true));

        var medical = planner.bestRoute(aster, borealis, new RouteWeights(1, 1, 10, 10, 1)).orElseThrow();
        var cargo = planner.bestRoute(aster, borealis, new RouteWeights(1, 10, 1, 1, 1)).orElseThrow();

        assertEquals(fast, medical.itinerary().segments().getFirst().id());
        assertEquals(12L, medical.itinerary().totalDistance());
        assertEquals(efficient, cargo.itinerary().segments().getFirst().id());
        assertEquals(8L, cargo.itinerary().totalDistance());
    }

    @Test
    void addsEachWeightedMetricToTheScore() {
        graph.addRoute(new Route(aster, borealis, 2, 5, 4, 6, 7, 0.25, 100, 0.5, true));
        var result = planner.bestRoute(aster, borealis, new RouteWeights(2, 3, 4, 8, 10)).orElseThrow();

        assertEquals(47 + 10 * Math.log(2), result.totalScore().doubleValue(), 1e-12);
    }

    @Test
    void reliabilityComparesEndToEndSurvivalInsteadOfAddingFailureProbabilities() {
        graph.addRoute(new Route(aster, cygnus, 1, 1, 1, 1, 1, 0, 10, 0.30, true));
        long first = graph.addRoute(new Route(aster, borealis, 1, 1, 1, 1, 1, 0, 10, 0.16, true));
        long second = graph.addRoute(new Route(borealis, cygnus, 1, 1, 1, 1, 1, 0, 10, 0.16, true));

        var result = planner.bestRoute(aster, cygnus, new RouteWeights(0, 0, 0, 0, 1)).orElseThrow();

        assertEquals(List.of(first, second), result.itinerary().segments().stream().map(edge -> edge.id()).toList());
        assertEquals(-2 * Math.log(0.84), result.totalScore().doubleValue(), 1e-12);
    }

    @Test
    void certainFailureIsExcludedOnlyWhenReliabilityHasWeight() {
        long failed = graph.addRoute(new Route(aster, borealis, 1, 1, 1, 1, 1, 0, 10, 1, true));
        var reliable = new RouteWeights(1, 0, 0, 0, 1);

        assertTrue(planner.bestRoute(aster, borealis, reliable).isEmpty());
        var distanceOnly = planner.bestRoute(aster, borealis, new RouteWeights(1, 0, 0, 0, 0)).orElseThrow();
        assertEquals(failed, distanceOnly.itinerary().segments().getFirst().id());
    }

    @Test
    void weightedSearchUsesOnlyAvailableDirectedRoutes() {
        long fast = graph.addRoute(new Route(aster, borealis, 1, 1, 1, 1, 1, 0, 10, 0, true));
        long slow = graph.addRoute(new Route(aster, borealis, 2, 4, 4, 4, 1, 0, 10, 0, true));
        graph.setRouteAvailability(fast, false);
        var timeOnly = new RouteWeights(0, 0, 1, 0, 0);

        assertEquals(slow, planner.bestRoute(aster, borealis, timeOnly).orElseThrow()
                .itinerary().segments().getFirst().id());
        assertTrue(planner.bestRoute(borealis, aster, timeOnly).isEmpty());
    }

    @Test
    void validatesWeightsAndAllowsOnePositiveCoefficient() {
        assertThrows(IllegalArgumentException.class, () -> new RouteWeights(0, 0, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new RouteWeights(0, -1, 0, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new RouteWeights(0, 0, Double.NaN, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new RouteWeights(0, 0, 0, Double.POSITIVE_INFINITY, 1));

        graph.addPlanet(aster);
        var self = planner.bestRoute(aster, aster, new RouteWeights(0, 0, 0, 1, 0)).orElseThrow();
        assertEquals(BigDecimal.ZERO, self.totalScore());
        assertTrue(self.itinerary().segments().isEmpty());
    }

    @Test
    void finiteInputsCanProduceScoresBeyondTheDoubleRange() {
        graph.addRoute(new Route(aster, borealis, 1, 1, 1, 1, Double.MAX_VALUE, 0, 10, 0, true));
        var result = planner.bestRoute(aster, borealis, new RouteWeights(0, 2, 0, 0, 0)).orElseThrow();

        assertTrue(result.totalScore().compareTo(BigDecimal.valueOf(Double.MAX_VALUE)) > 0);
    }
}
