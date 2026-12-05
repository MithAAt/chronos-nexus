package chronosnexus;

import java.util.List;
import java.util.Map;

import chronosnexus.Event.InventoryOwner;
import chronosnexus.EventProcessor.InventoryKey;
import chronosnexus.ResourceAllocator.Site;
import chronosnexus.ResourceAllocator.StockPoint;
import org.junit.jupiter.api.Test;

import static chronosnexus.ResourceType.FOOD;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EventProcessorTest {
    @Test
    void processesAllFourCategoriesInStableChronologicalOrder() {
        var scenario = SyntheticMissionScenario.create();
        var resources = scenario.resources();
        var stocks = List.of(new StockPoint(new Site(resources.colony().location(), InventoryOwner.COLONY),
                resources.colony().resources()));
        var state = new EventProcessor(resources.graph(), List.of(scenario.spacecraft()), List.of(), stocks, 0);
        var requested = scenario.events().getFirst();
        var closed = scenario.events().get(1);
        var route = (Event.RouteAvailabilityChanged) closed.change();
        long otherId = resources.graph().getOutgoingIdentifiedRoutes(resources.aster()).getFirst().id();
        Route untouched = state.route(otherId);
        var reopened = new Event(closed.hour(), 0, new Event.RouteAvailabilityChanged(route.routeId(), true));
        var inventory = new ResourceInventory(100, 500, 4, 48, 1);
        var inventoryKey = new InventoryKey(stocks.getFirst().site(), FOOD);
        var changedStock = new Event(5, 0.8, new Event.ResourceInventoryChanged(resources.colony().location(),
                InventoryOwner.COLONY, FOOD, inventory));
        var terms = new Event(6, 0.8, new Event.MissionTermsChanged(scenario.mission().id(), 10, 9));

        var results = state.process(List.of(scenario.events().getLast(), terms, closed, requested, reopened,
                changedStock, scenario.events().get(3)));

        assertTrue(results.stream().allMatch(EventProcessor.Outcome::applied));
        assertEquals(List.of(0L, 4L, 4L, 5L, 6L, 6L, 7L), results.stream().map(r -> r.event().hour()).toList());
        assertEquals(closed, results.get(1).event());
        assertEquals(reopened, results.get(2).event());
        assertTrue(state.route(route.routeId()).available());
        assertSame(untouched, state.route(otherId));
        assertEquals(new EventProcessor.InventorySnapshot(inventory, 5), state.inventory(inventoryKey));
        assertFalse(state.spacecraft(scenario.spacecraft().id()).operational());
        assertEquals(10, state.mission(scenario.mission().id()).priority());
        assertEquals(9, state.mission(scenario.mission().id()).deadlineHour());
        assertEquals(Mission.Status.FAILED, state.mission(scenario.mission().id()).status());
        assertEquals(200, resources.colony().resources().get(FOOD).stock());
    }

    @Test
    void rejectedChangesLeaveClockAndScenarioUntouched() {
        var scenario = SyntheticMissionScenario.create();
        var resources = scenario.resources();
        var state = new EventProcessor(resources.graph(), List.of(scenario.spacecraft()),
                List.of(scenario.mission()), List.of(), 3);
        Route route = state.route(1);
        var result = state.process(List.of(
                new Event(2, 0, new Event.RouteAvailabilityChanged(1, false)),
                new Event(4, 0, new Event.RouteAvailabilityChanged(99, false)),
                new Event(5, 0, new Event.ResourceInventoryChanged(resources.colony().location(),
                        InventoryOwner.COLONY, FOOD, new ResourceInventory(0, 1, 0, 0, 1))),
                new Event(6, 0, new Event.MissionRequested(scenario.mission())),
                new Event(7, 0, new Event.MissionStatusChanged(scenario.mission().id(), Mission.Status.COMPLETED))));

        assertTrue(result.stream().noneMatch(EventProcessor.Outcome::applied));
        assertEquals(3, state.hour());
        assertSame(route, state.route(1));
        assertSame(scenario.mission(), state.mission(scenario.mission().id()));
        assertSame(scenario.spacecraft(), state.spacecraft(scenario.spacecraft().id()));
        assertThrows(IllegalArgumentException.class, () -> state.inventory(
                new InventoryKey(new Site(resources.colony().location(), InventoryOwner.COLONY), FOOD)));
    }

    @Test
    void recordsColonyDiscoveryAndPopulationWithoutRewritingExistingVertices() {
        var graph = new GalaxyGraph();
        var original = new Planet("Aster");
        graph.addPlanet(original);
        var state = new EventProcessor(graph, List.of(), List.of(), List.of(), 0);
        var colony = new Colony(new Planet("New Colony"), 5, Map.of(FOOD, new ResourceInventory(1, 2, 1, 0, 1)));

        state.apply(new Event(1, 0, new Event.ColonyDiscovered(colony)));
        state.apply(new Event(2, 0, new Event.PopulationChanged(original, 300)));

        assertSame(colony, state.discoveredColony(colony.location()));
        assertTrue(graph.getPlanets().contains(colony.location()));
        assertEquals(300, state.planet(original).population());
        assertEquals(0, original.population());
    }
}
