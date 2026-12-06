package chronosnexus;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UncertaintySimulationTest {
    private final Planet aster = new Planet("Aster");
    private final Planet borealis = new Planet("Borealis");
    private final Planet cygnus = new Planet("Cygnus");
    private final MonteCarloSimulator simulator = new MonteCarloSimulator();

    @Test
    void fixedTimesIncludeExactDeadlineAndReportImpossibleDeadlineSeparately() {
        var route = leg(aster, borealis, 4, 4, 4, 0, 10, true);
        var onTime = simulator.simulate(List.of(route), 2, 4, 100, 3);
        assertEquals(1, onTime.successProbability());
        assertEquals(1, onTime.onTimeProbability());
        assertEquals(new MonteCarloSimulator.TravelStats(4, 4, 4, 0, 0), onTime.successfulTrips().orElseThrow());

        var late = simulator.simulate(List.of(route), 2, 3, 100, 3);
        assertEquals(1, late.successProbability());
        assertEquals(0, late.onTimeProbability());
        assertEquals(1, late.lateArrivalProbability());
        assertEquals(1, late.successfulTrips().orElseThrow().meanDelayHours());
    }

    @Test
    void asymmetricIntervalMatchesAnalyticalMeanAndDeadlineProbability() {
        var route = leg(aster, borealis, 4, 2, 10, 0, 10, true);
        var result = simulator.simulate(List.of(route), 2, 3, 20_000, 1206);
        var times = result.successfulTrips().orElseThrow();
        assertEquals(4.0, times.meanHours(), 0.08);
        assertEquals(0.5, result.onTimeProbability(), 0.02);
        assertTrue(times.minHours() >= 2 && times.maxHours() <= 10);
        assertTrue(times.standardDeviationHours() > 0);
        assertEquals(result, simulator.simulate(List.of(route), 2, 3, 20_000, 1206));
    }

    @Test
    void certainFailureAndBlockedLegHaveNoArrivalStatistics() {
        for (Route route : List.of(leg(aster, borealis, 2, 2, 2, 1, 10, true),
                leg(aster, borealis, 2, 2, 2, 0, 10, false))) {
            var result = simulator.simulate(List.of(route), 2, 10, 100, 3);
            assertEquals(0, result.analyticalSuccess());
            assertEquals(0, result.successProbability());
            assertEquals(0, result.onTimeProbability());
            assertEquals(0, result.lateArrivalProbability());
            assertTrue(result.successfulTrips().isEmpty());
        }
    }

    @Test
    void independentMultilegSuccessMatchesProductAndAddsTime() {
        var first = leg(aster, borealis, 2, 2, 2, 0.2, 10, true);
        var second = leg(borealis, cygnus, 3, 3, 3, 0.25, 10, true);
        var result = simulator.simulate(List.of(first, second), 2, 5, 20_000, 77);
        assertEquals(0.6, result.analyticalSuccess(), 1e-12);
        assertEquals(0.6, result.successProbability(), 0.02);
        assertEquals(result.successProbability(), result.onTimeProbability());
        assertEquals(5, result.successfulTrips().orElseThrow().meanHours(), 1e-12);
    }

    @Test
    void boundaryMeansAreDegenerateAndSpeedSetsMinimumDuration() {
        var route = leg(aster, borealis, 2, 2, 10, 0, 10, true);
        var result = simulator.simulate(List.of(route), 0.25, 3, 20, 3);
        assertEquals(4, result.successfulTrips().orElseThrow().meanHours());
        assertEquals(1, result.lateArrivalProbability());
        assertEquals(1, simulator.simulate(List.of(), 2, 0, 1, 3).onTimeProbability());
        assertThrows(IllegalArgumentException.class, () -> simulator.simulate(List.of(route), 2, 3, 0, 3));
    }

    @Test
    void policiesChooseDifferentRoutesFromSameFeasibleCandidates() {
        var result = UncertaintyComparison.run();
        assertEquals(2, result.candidates().size());
        assertEquals(1, result.deterministic().delivery().segments().getFirst().id());
        assertEquals(2, result.uncertaintyAware().delivery().segments().getFirst().id());
        assertTrue(result.uncertaintyAware().estimate().onTimeProbability()
                > result.deterministic().estimate().onTimeProbability());
        assertEquals(8, result.deterministic().nominalOperatingCost().intValueExact());
        assertEquals(12, result.uncertaintyAware().nominalOperatingCost().intValueExact());
    }

    @Test
    void excludesBlockedAndUndersizedRoutesAndDoesNotMutateGraphOrShip() {
        var graph = new GalaxyGraph();
        long blocked = graph.addRoute(leg(aster, borealis, 1, 1, 1, 0, 10, false));
        graph.addRoute(leg(aster, borealis, 1, 1, 1, 0, 2, true));
        long open = graph.addRoute(leg(aster, borealis, 3, 3, 3, 0, 10, true));
        var before = List.copyOf(graph.getOutgoingIdentifiedRoutes(aster));
        var ship = ship(10, aster);
        var planner = new MissionUncertaintyPlanner(graph);
        var result = planner.compare(mission(3, 10), ship, 0, 10, 3).orElseThrow();
        assertEquals(1, result.candidates().size());
        assertEquals(open, result.uncertaintyAware().delivery().segments().getFirst().id());
        assertEquals(before, graph.getOutgoingIdentifiedRoutes(aster));
        assertFalse(graph.getRoute(blocked).available());
        assertEquals(10, ship.currentFuel());
    }

    @Test
    void rejectsUnreachableAndNominallyInfeasibleMissions() {
        var graph = new GalaxyGraph();
        graph.addPlanet(aster);
        graph.addPlanet(borealis);
        var planner = new MissionUncertaintyPlanner(graph);
        assertTrue(planner.compare(mission(3, 10), ship(10, aster), 0, 10, 3).isEmpty());

        graph.addRoute(leg(aster, borealis, 4, 4, 4, 0, 10, true));
        assertTrue(planner.compare(mission(3, 3), ship(10, aster), 0, 10, 3).isEmpty());
        assertTrue(planner.compare(mission(3, 10), ship(0, aster), 0, 10, 3).isEmpty());
    }

    @Test
    void includesRepositioningAndRemainingFuelInBothPolicies() {
        var graph = new GalaxyGraph();
        graph.addRoute(leg(cygnus, aster, 2, 2, 2, 0, 0, true));
        graph.addRoute(leg(aster, borealis, 3, 3, 3, 0, 10, true));
        var planner = new MissionUncertaintyPlanner(graph);
        var result = planner.compare(mission(3, 5), ship(2, cygnus), 0, 10, 3).orElseThrow();
        assertEquals(5, result.deterministic().nominalHours().intValueExact());
        assertEquals(2, result.uncertaintyAware().fuelUsed().intValueExact());
        assertEquals(1, result.uncertaintyAware().estimate().onTimeProbability());
        assertTrue(planner.compare(mission(3, 5), ship(1, cygnus), 0, 10, 3).isEmpty());
    }

    private static Route leg(Planet from, Planet to, double mean, double min, double max, double failure,
                             int capacity, boolean open) {
        return new Route(from, to, 1, mean, min, max, 1, 0, capacity, failure, open);
    }

    private Mission mission(long cargo, long deadline) {
        return new Mission("M", Mission.Type.RESUPPLY, aster, borealis, ResourceType.FOOD, cargo,
                1, 1, deadline, new Mission.Requirements(0, 0, 0), Mission.Status.PENDING);
    }

    private static Spacecraft ship(double fuel, Planet location) {
        return new Spacecraft("S", location, 10, 10, fuel, 2, 1, 2, 0, true);
    }
}
