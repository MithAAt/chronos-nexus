package chronosnexus;

import java.math.BigInteger;
import java.util.List;
import java.util.Map;
import java.util.Set;

import chronosnexus.Event.InventoryOwner;
import chronosnexus.IncrementalReplanner.Mode;
import chronosnexus.ResourceAllocator.Site;
import chronosnexus.ResourceAllocator.StockPoint;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IncrementalReplannerTest {
    @Test
    void repairsAChainAndKeepsAnUnrelatedAssignmentByIdentity() {
        var fixture = ReplanningScenarios.local();
        var independent = fixture.initial().scheduled().getLast();
        var result = fixture.replanner().replan(fixture.event());

        assertEquals(Mode.INCREMENTAL, result.mode());
        assertEquals(Set.of("first"), result.directlyAffected());
        assertEquals(Set.of("next"), result.indirectlyAffected());
        assertEquals(2, result.metrics().recalculated());
        assertEquals(1, result.metrics().reused());
        assertEquals(3, result.metrics().feasible());
        assertSame(independent, result.schedule().scheduled().getFirst());
        assertEquals(List.of(2L, 3L), result.schedule().scheduled().get(1).delivery().segments()
                .stream().map(edge -> edge.id()).toList());
    }

    @Test
    void rebuildsIndexAfterRepairAndUsesTheCurrentAlternative() {
        var fixture = ReplanningScenarios.local();
        var first = fixture.replanner().replan(fixture.event());
        assertEquals(3, first.metrics().feasible());

        var reopened = fixture.replanner().replan(new Event(2, 0, new Event.RouteAvailabilityChanged(1, true)));
        assertTrue(reopened.directlyAffected().isEmpty());

        var closedAlternative = fixture.replanner().replan(new Event(3, 1,
                new Event.RouteAvailabilityChanged(2, false)));
        assertEquals(Set.of("first"), closedAlternative.directlyAffected());
        assertEquals(Set.of("next"), closedAlternative.indirectlyAffected());
        assertEquals(List.of(1L), closedAlternative.schedule().scheduled().get(1).delivery().segments()
                .stream().map(edge -> edge.id()).toList());
    }

    @Test
    void fullFallbackReleasesSharedCapacityAndRestoresTheHigherPriorityMission() {
        var fixture = ReplanningScenarios.capacity();
        var result = fixture.replanner().replan(fixture.event());
        var baseline = ReplanningScenarios.capacity();
        var full = baseline.replanner().replanFully(baseline.event());

        assertEquals(Mode.FALLBACK_FULL, result.mode());
        assertEquals(3, result.metrics().recalculated());
        assertEquals(2, full.metrics().recalculated());
        assertEquals(0, result.metrics().reused());
        assertEquals("high", result.schedule().scheduled().getFirst().mission().id());
        assertEquals("low", result.schedule().unscheduled().getFirst().mission().id());
        assertEquals(full.schedule(), result.schedule());
    }

    @Test
    void repairsAfterShipFailureUsingAFuelCapableReplacement() {
        var graph = new GalaxyGraph();
        var aster = new Planet("Aster");
        var borealis = new Planet("Borealis");
        ReplanningScenarios.route(graph, aster, borealis, 2, 5);
        var mission = ReplanningScenarios.mission("M", aster, borealis, 2, 9);
        var fleet = List.of(ReplanningScenarios.ship("alpha", aster, 8, 20),
                ReplanningScenarios.ship("beta", aster, 8, 20));
        var initial = new MissionScheduler(graph).schedule(List.of(mission), fleet, 0);
        var state = new EventProcessor(graph, fleet, List.of(mission), List.of(), 0);
        var replanner = new IncrementalReplanner(state, initial);

        var result = replanner.replan(new Event(2, 1,
                new Event.SpacecraftAvailabilityChanged("alpha", false, 9)));

        assertEquals(Mode.INCREMENTAL, result.mode());
        assertEquals("beta", result.schedule().scheduled().getFirst().spacecraftId());
        assertTrue(result.schedule().scheduled().getFirst().departureHour() >= 8);
    }

    @Test
    void doesNotReuseAnInterruptedShipWithoutExecutionTelemetry() {
        var graph = new GalaxyGraph();
        var aster = new Planet("Aster");
        var borealis = new Planet("Borealis");
        long id = ReplanningScenarios.route(graph, aster, borealis, 4, 8);
        var missions = List.of(ReplanningScenarios.mission("M", aster, borealis, 2, 9));
        var fleet = List.of(ReplanningScenarios.ship("S", aster, 0, 20));
        var initial = new MissionScheduler(graph).schedule(missions, fleet, 0);
        var replanner = new IncrementalReplanner(new EventProcessor(graph, fleet, missions, List.of(), 0), initial);

        var interrupted = replanner.replan(new Event(1, 1, new Event.RouteAvailabilityChanged(id, false)));
        assertEquals(List.of("M"), interrupted.interrupted());
        assertTrue(interrupted.schedule().scheduled().isEmpty());
        var reopened = replanner.replan(new Event(2, 0, new Event.RouteAvailabilityChanged(id, true)));
        assertEquals(List.of("M"), reopened.interrupted());
        assertTrue(reopened.schedule().scheduled().isEmpty());
    }

    @Test
    void inventoryChangeKeepsTheValidReservationAndRejectsSecondWithdrawal() {
        var graph = new GalaxyGraph();
        Planet aster = new Planet("Aster");
        Planet borealis = new Planet("Borealis");
        Planet cygnus = new Planet("Cygnus");
        ReplanningScenarios.route(graph, aster, borealis, 1, 10);
        ReplanningScenarios.route(graph, aster, cygnus, 1, 10);
        var stock = new StockPoint(site(aster), Map.of(ResourceType.FOOD, new ResourceInventory(8, 8, 0, 0, 1)));
        var stocks = List.of(stock,
                new StockPoint(site(borealis), Map.of(ResourceType.FOOD, new ResourceInventory(1, 10, 0, 5, 1))),
                new StockPoint(site(cygnus), Map.of(ResourceType.FOOD, new ResourceInventory(1, 10, 0, 5, 1))));
        var fleet = List.of(ReplanningScenarios.ship("alpha", aster, 0, 20),
                ReplanningScenarios.ship("beta", aster, 0, 20));
        var plan = new PreventiveSupplyPlanner(graph).plan(stocks, List.of(ResourceType.FOOD), fleet, 0, 1);
        var missions = plan.candidates().stream().map(PreventiveSupplyPlanner.SupplyCandidate::mission).toList();
        var replanner = new IncrementalReplanner(new EventProcessor(graph, fleet, missions, stocks, 0), plan, 1);

        var result = replanner.replan(new Event(0, 1, new Event.ResourceInventoryChanged(aster,
                InventoryOwner.PLANET, ResourceType.FOOD, new ResourceInventory(6, 8, 0, 0, 1))));

        assertEquals(2, result.directlyAffected().size());
        assertEquals(1, result.metrics().feasible());
        assertEquals(BigInteger.valueOf(4), result.metrics().uncoveredUnits());
        assertEquals(1, result.schedule().unscheduled().size());
        assertEquals(8, stock.resources().get(ResourceType.FOOD).stock());
    }

    @Test
    void preservingAValidRouteCanCostMoreThanFullReplanning() {
        var local = ReplanningScenarios.opportunity();
        var baseline = ReplanningScenarios.opportunity();
        var result = local.replanner().replan(local.event());
        var full = baseline.replanner().replanFully(baseline.event());

        assertEquals(0, result.metrics().recalculated());
        assertEquals(1, result.metrics().reused());
        assertEquals(1, full.metrics().recalculated());
        assertEquals(result.metrics().feasible(), full.metrics().feasible());
        assertTrue(result.metrics().operatingCost().compareTo(full.metrics().operatingCost()) > 0);
    }

    private static Site site(Planet planet) {
        return new Site(planet, InventoryOwner.PLANET);
    }
}
