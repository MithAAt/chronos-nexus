package chronosnexus;

import java.math.BigInteger;
import java.util.List;
import java.util.Map;

import chronosnexus.Event.InventoryOwner;
import chronosnexus.ResourceAllocator.Site;
import chronosnexus.ResourceAllocator.StockPoint;
import org.junit.jupiter.api.Test;

import static chronosnexus.ResourceType.FOOD;
import static chronosnexus.ResourceType.WATER;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResourceAllocatorTest {
    private final GalaxyGraph graph = new GalaxyGraph();
    private final Planet aster = new Planet("Aster");
    private final Planet borealis = new Planet("Borealis");
    private final Planet cygnus = new Planet("Cygnus");

    @Test
    void plansSupplyBeforeThePredictedShortageInTheSyntheticScenario() {
        var scenario = SyntheticResourceScenario.create();
        var allocation = new ResourceAllocator(scenario.graph()).allocate(List.of(
                new StockPoint(site(scenario.aster()), scenario.aster().resources()),
                new StockPoint(new Site(scenario.colony().location(), InventoryOwner.COLONY),
                        scenario.colony().resources())), List.of(FOOD), 6, 10);

        var proposal = allocation.proposals().getFirst();
        assertEquals(1, allocation.proposals().size());
        assertEquals(50, proposal.amount());
        assertEquals(198, proposal.deadlineHour());
        assertEquals(List.of(1L, 2L), proposal.routeIds());
        assertTrue(proposal.fitsDeadlineByTravelTime());
        assertEquals(BigInteger.ZERO, allocation.needs().getFirst().unallocated());
        assertEquals(BigInteger.ZERO, allocation.needs().getFirst().notCoveredByTravelTime());
    }

    @Test
    void servesHigherPriorityBeforeCheaperDemandWhenSupplyIsScarce() {
        addRoute(aster, borealis, 9, 4, 0);
        addRoute(aster, cygnus, 1, 4, 0);
        var result = allocate(List.of(point(aster, donor(5)), point(borealis, demand(4, 1)),
                point(cygnus, demand(4, 0.2))));

        assertEquals(4, result.needs().get(0).allocated());
        assertEquals(1, result.needs().get(1).allocated());
        assertEquals(BigInteger.valueOf(3), result.needs().get(1).unallocated());
        assertEquals(5, result.proposals().stream().mapToLong(ResourceAllocator.SupplyProposal::amount).sum());
    }

    @Test
    void respectsBlockedDirectedRoutesAndSharedBottleneck() {
        long blocked = addRoute(aster, cygnus, 1, 10, 0);
        graph.setRouteAvailability(blocked, false);
        long bottleneck = addRoute(aster, borealis, 1, 2, 0);
        long onward = addRoute(borealis, cygnus, 1, 5, 0);
        addRoute(cygnus, aster, 1, 10, 0);
        var result = allocate(List.of(point(aster, donor(10)), point(borealis, demand(1, 1)),
                point(cygnus, demand(3, 1))));

        assertEquals(BigInteger.valueOf(2), result.needs().get(1).unallocated());
        assertEquals(2, result.proposals().stream().filter(p -> p.routeIds().contains(bottleneck))
                .mapToLong(ResourceAllocator.SupplyProposal::amount).sum());
        assertTrue(result.proposals().stream().anyMatch(p -> p.routeIds().equals(List.of(bottleneck, onward))));
        assertTrue(result.proposals().stream().noneMatch(p -> p.routeIds().contains(blocked)));
    }

    @Test
    void residualReroutingFindsKnownOptimumInsteadOfGreedyPairing() {
        Planet draco = new Planet("Draco");
        addRoute(aster, cygnus, 1, 1, 0);
        long crossOne = addRoute(aster, draco, 2, 1, 0);
        long crossTwo = addRoute(borealis, cygnus, 2, 1, 0);
        addRoute(borealis, draco, 10, 1, 0);
        var result = allocate(List.of(point(aster, donor(1)), point(borealis, donor(1)),
                point(cygnus, demand(1, 1)), point(draco, demand(1, 1))));

        assertEquals(2, result.proposals().size());
        assertTrue(result.proposals().stream().anyMatch(p -> p.routeIds().equals(List.of(crossOne))));
        assertTrue(result.proposals().stream().anyMatch(p -> p.routeIds().equals(List.of(crossTwo))));
        assertEquals(4, result.proposals().stream().mapToLong(p ->
                p.amount() * graph.getRoute(p.routeIds().getFirst()).distance()).sum());
    }

    @Test
    void sharesRouteCapacityAcrossResourcesInDeclaredOrder() {
        addRoute(aster, borealis, 1, 5, 0);
        var result = new ResourceAllocator(graph).allocate(List.of(
                new StockPoint(site(aster), Map.of(FOOD, donor(4), WATER, donor(4))),
                new StockPoint(site(borealis), Map.of(FOOD, demand(4, 1), WATER, demand(4, 1)))),
                List.of(WATER, FOOD), 0, 1);

        assertEquals(WATER, result.proposals().getFirst().resource());
        assertEquals(4, result.needs().get(0).allocated());
        assertEquals(1, result.needs().get(1).allocated());
    }

    @Test
    void limitsReceiptsByStorageAndDistinguishesLateProposals() {
        addRoute(aster, borealis, 1, 20, 8);
        var result = allocate(List.of(point(aster, donor(10)),
                point(borealis, new ResourceInventory(1, 2, 0, 10, 1))));

        assertEquals(2, result.proposals().getFirst().deadlineHour());
        assertFalse(result.proposals().getFirst().fitsDeadlineByTravelTime());
        assertEquals(2, result.needs().getFirst().allocated());
        assertEquals(BigInteger.valueOf(7), result.needs().getFirst().unallocated());
        assertEquals(BigInteger.valueOf(9), result.needs().getFirst().notCoveredByTravelTime());
    }

    @Test
    void reportsNoNeedOrUnreachableNeedWithoutCreatingProposals() {
        graph.addPlanet(aster);
        graph.addPlanet(borealis);
        assertTrue(allocate(List.of(point(aster, donor(2)))).needs().isEmpty());

        var result = allocate(List.of(point(aster, donor(2)), point(borealis, demand(3, 1))));
        assertTrue(result.proposals().isEmpty());
        assertEquals(BigInteger.valueOf(3), result.needs().getFirst().unallocated());
    }

    @Test
    void rejectsDuplicateStockPointsAndResourceTypes() {
        graph.addPlanet(aster);
        StockPoint stock = point(aster, donor(1));

        assertThrows(IllegalArgumentException.class, () -> allocate(List.of(stock, stock)));
        assertThrows(IllegalArgumentException.class,
                () -> new ResourceAllocator(graph).allocate(List.of(stock), List.of(FOOD, FOOD), 0, 1));
    }

    private ResourceAllocator.Allocation allocate(List<StockPoint> stocks) {
        return new ResourceAllocator(graph).allocate(stocks, List.of(FOOD), 0, 1);
    }

    private long addRoute(Planet from, Planet to, int distance, int capacity, double hours) {
        return graph.addRoute(new Route(from, to, distance, hours, hours, hours, 0, 0, capacity, 0, true));
    }

    private static StockPoint point(Planet planet, ResourceInventory resource) {
        return new StockPoint(site(planet), Map.of(FOOD, resource));
    }

    private static Site site(Planet planet) {
        return new Site(planet, InventoryOwner.PLANET);
    }

    private static ResourceInventory donor(long stock) {
        return new ResourceInventory(stock, stock, 0, 0, 0);
    }

    private static ResourceInventory demand(long amount, double importance) {
        return new ResourceInventory(0, amount, 0, amount, importance);
    }
}
