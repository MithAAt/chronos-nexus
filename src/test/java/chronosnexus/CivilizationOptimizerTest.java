package chronosnexus;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import chronosnexus.CivilizationOptimizer.MissionOrder;
import chronosnexus.CivilizationOptimizer.Scenario;
import chronosnexus.CivilizationOptimizer.Shipment;
import chronosnexus.CivilizationScore.Term;
import chronosnexus.Event.InventoryOwner;
import chronosnexus.EventProcessor.InventoryKey;
import chronosnexus.ResourceAllocator.Site;
import chronosnexus.ResourceAllocator.StockPoint;
import org.junit.jupiter.api.Test;

import static chronosnexus.ResourceType.FOOD;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CivilizationOptimizerTest {
    @Test
    void demoUsesAllSubsystemsAndRepairsOnlyTheAffectedAssignment() {
        var scenario = CivilizationDemo.scenario();
        var session = new CivilizationOptimizer().optimize(scenario);
        var before = session.current();

        assertEquals(2, before.feasibleMissions());
        assertEquals(1001, before.coveredPriority());
        assertEquals(4, before.investments().totalCost());
        assertEquals(1, before.initialAllocation().proposals().size());
        assertEquals(1, before.routes().getFirst().shortest().orElseThrow().totalDistance());
        assertEquals(4, before.routes().getFirst().weighted().orElseThrow().itinerary().totalDistance());
        assertEquals(BigInteger.ZERO, before.uncoveredShortage());
        assertEquals(0, before.observedCompleted());
        assertEquals(2, before.projections().size());

        var update = session.apply(new Event(1, 1, new Event.RouteAvailabilityChanged(1, false)));
        assertEquals(1, update.repair().metrics().recalculated());
        assertEquals(1, update.repair().metrics().reused());
        assertSame(before.schedule().scheduled().getLast(), update.plan().schedule().scheduled().getFirst());
        var repaired = update.plan().schedule().scheduled().getLast();
        assertEquals(List.of(2L, 3L), repaired.delivery().segments().stream().map(edge -> edge.id()).toList());
        assertEquals(8, repaired.arrivalHour());
        assertEquals(BigInteger.ZERO, update.plan().uncoveredShortage());
        assertEquals(0, update.plan().observedCompleted());
        for (var stock : scenario.stocks()) {
            assertEquals(stock.resources().get(FOOD), session.inventory(new InventoryKey(stock.site(), FOOD)).inventory());
        }
    }

    @Test
    void requestedAndPreventiveMissionsShareStockAndRouteCapacity() {
        var graph = new GalaxyGraph();
        var origin = new Planet("Aster");
        var destination = new Planet("Borealis");
        graph.addRoute(new Route(origin, destination, 2, 2, 2, 2, 1, 0, 5, 0, true));
        var from = new Site(origin, InventoryOwner.PLANET);
        var to = new Site(destination, InventoryOwner.COLONY);
        var orders = List.of(new MissionOrder(new Mission("supply-1", Mission.Type.RESUPPLY, origin, destination,
                FOOD, 4, 2000, 1, 2, new Mission.Requirements(0, 0, 0), Mission.Status.PENDING),
                Optional.of(new Shipment(from, to))));
        var stocks = List.of(new StockPoint(from, Map.of(FOOD, new ResourceInventory(5, 10, 0, 0, 1))),
                new StockPoint(to, Map.of(FOOD, new ResourceInventory(4, 10, 0, 8, 1))));
        var ship = new Spacecraft("A", origin, 5, 10, 10, 2, 1, 1, 0, true);
        var scenario = new Scenario(graph, List.of(ship), orders, stocks, List.of(FOOD), List.of(),
                0, 0, 1, List.of(), 20, 5, CivilizationScore.defaults());

        var session = new CivilizationOptimizer().optimize(scenario);
        var plan = session.current();
        assertEquals(1, plan.schedule().scheduled().size());
        assertEquals("supply-1", plan.schedule().scheduled().getFirst().mission().id());
        assertEquals(2, plan.schedule().scheduled().getFirst().arrivalHour());
        assertEquals("supply-2", plan.schedule().unscheduled().getFirst().mission().id());
        assertEquals(BigInteger.ZERO, plan.uncoveredShortage());
        assertEquals(5, session.inventory(new InventoryKey(from, FOOD)).inventory().stock());
    }

    @Test
    void deliveryProposalWithoutShipRemainsAnUncoveredShortage() {
        var source = CivilizationDemo.scenario();
        var scenario = new Scenario(source.graph(), List.of(), List.of(), source.stocks(), source.resourceOrder(),
                List.of(), 0, 0, 1, List.of(), 10, 5, CivilizationScore.defaults());
        var plan = new CivilizationOptimizer().optimize(scenario).current();

        assertEquals(1, plan.initialAllocation().proposals().size());
        assertEquals(0, plan.feasibleMissions());
        assertEquals(0, plan.observedCompleted());
        assertEquals(BigInteger.valueOf(6), plan.uncoveredShortage());
        assertTrue(plan.projections().isEmpty());
    }

    @Test
    void scoreWeightsRewardsAndPenaltiesIndependently() {
        var score = new CivilizationScore(Map.of(Term.RESOURCE_SECURITY, BigDecimal.valueOf(3),
                Term.RISK, BigDecimal.valueOf(2)));
        assertEquals(BigDecimal.valueOf(8), score.evaluate(Map.of(Term.RESOURCE_SECURITY, BigDecimal.valueOf(4),
                Term.RISK, BigDecimal.valueOf(2), Term.MISSION_SUCCESS, BigDecimal.TEN)));
        assertThrows(IllegalArgumentException.class,
                () -> new CivilizationScore(Map.of(Term.MISSION_SUCCESS, BigDecimal.valueOf(-1))));
    }

    @Test
    void zeroBudgetAndEmptyScenarioYieldAnEmptyPlan() {
        var scenario = new Scenario(new GalaxyGraph(), List.of(), List.of(), List.of(), List.of(), List.of(),
                0, 0, 0, List.of(), 1, 0, CivilizationScore.defaults());
        var plan = new CivilizationOptimizer().optimize(scenario).current();

        assertEquals(0, plan.feasibleMissions());
        assertEquals(0, plan.investments().remainingBudget());
        assertEquals(0, plan.score().signum());
    }
}
