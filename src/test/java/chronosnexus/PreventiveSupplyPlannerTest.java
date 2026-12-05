package chronosnexus;

import java.util.List;
import java.util.Map;

import chronosnexus.Event.InventoryOwner;
import chronosnexus.ResourceAllocator.Site;
import chronosnexus.ResourceAllocator.StockPoint;
import org.junit.jupiter.api.Test;

import static chronosnexus.ResourceType.FOOD;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PreventiveSupplyPlannerTest {
    private final GalaxyGraph graph = new GalaxyGraph();
    private final Planet aster = new Planet("Aster");
    private final Planet borealis = new Planet("Borealis");
    private final Planet cygnus = new Planet("Cygnus");

    @Test
    void schedulesPreventiveSupplyBeforeDepletionWithoutChangingRealInventory() {
        var scenario = SyntheticResourceScenario.create();
        var origin = new StockPoint(new Site(scenario.aster(), InventoryOwner.PLANET), scenario.aster().resources());
        var destination = new StockPoint(new Site(scenario.colony().location(), InventoryOwner.COLONY),
                scenario.colony().resources());
        var plan = new PreventiveSupplyPlanner(scenario.graph()).plan(List.of(origin, destination), List.of(FOOD),
                List.of(ship("S", scenario.aster(), 80, true)), 0, 10);

        var delivered = plan.schedule().scheduled().getFirst();
        assertEquals(192, delivered.mission().deadlineHour());
        assertEquals(50, delivered.mission().cargoAmount());
        assertTrue(delivered.arrivalHour() < delivered.mission().deadlineHour());
        assertEquals(1_000, origin.resources().get(FOOD).stock());
        assertEquals(200, destination.resources().get(FOOD).stock());
    }

    @Test
    void createsNoCandidatesWhenNoShortageIsPredicted() {
        graph.addPlanet(aster);
        var plan = new PreventiveSupplyPlanner(graph).plan(
                List.of(stock(aster, 5, 10, 0)), List.of(FOOD), List.of(), 0, 2);

        assertTrue(plan.allocation().needs().isEmpty());
        assertTrue(plan.candidates().isEmpty());
        assertTrue(plan.schedule().scheduled().isEmpty());
    }

    @Test
    void reportsPreventiveDeliveryThatCannotBeScheduled() {
        route(aster, borealis);
        var plan = new PreventiveSupplyPlanner(graph).plan(
                List.of(stock(aster, 20, 20, 0), stock(borealis, 2, 8, 8)),
                List.of(FOOD), List.of(ship("broken", aster, 20, false)), 0, 1);

        assertEquals(1, plan.candidates().size());
        assertTrue(plan.schedule().scheduled().isEmpty());
        assertEquals(MissionScheduler.Reason.NO_OPERATIONAL_SPACECRAFT,
                plan.schedule().unscheduled().getFirst().reason());
    }

    @Test
    void waitsForStorageAndDoesNotOverbookTheSameInventory() {
        route(aster, cygnus);
        route(borealis, cygnus);
        StockPoint destination = stock(cygnus, 8, 8, 8);
        var plan = new PreventiveSupplyPlanner(graph).plan(
                List.of(stock(aster, 4, 4, 0), stock(borealis, 4, 4, 0), destination),
                List.of(FOOD), List.of(ship("one", aster, 4, true), ship("two", borealis, 4, true)), 0, 2);

        assertEquals(2, plan.candidates().size());
        assertEquals(1, plan.schedule().scheduled().size());
        var delivery = plan.schedule().scheduled().getFirst();
        assertEquals(23, delivery.arrivalHour());
        assertEquals(4, delivery.mission().cargoAmount());
        assertEquals(MissionScheduler.Reason.STOCK_OR_STORAGE, plan.schedule().unscheduled().getFirst().reason());
        assertEquals(8, destination.resources().get(FOOD).stock());
    }

    @Test
    void reservesEachUnitOfDonorStockOnlyOnce() {
        route(aster, borealis);
        route(aster, cygnus);
        StockPoint donor = stock(aster, 5, 5, 0);
        StockPoint first = stock(borealis, 0, 10, 0);
        StockPoint second = stock(cygnus, 0, 10, 0);
        var ledger = new StockReservations(List.of(donor, first, second), 0, 1);
        var work = List.of(supplyJob("first", donor.site(), first.site(), 2),
                supplyJob("second", donor.site(), second.site(), 1));
        var schedule = new MissionScheduler(graph).scheduleJobs(work,
                List.of(ship("one", aster, 4, true), ship("two", aster, 4, true)), 0, ledger);

        assertEquals(1, schedule.scheduled().size());
        assertEquals(4, schedule.scheduled().getFirst().mission().cargoAmount());
        assertEquals(MissionScheduler.Reason.STOCK_OR_STORAGE, schedule.unscheduled().getFirst().reason());
        assertEquals(5, donor.resources().get(FOOD).stock());
    }

    private static MissionScheduler.Job supplyJob(String id, Site origin, Site destination, int priority) {
        var mission = new Mission(id, Mission.Type.RESUPPLY, origin.location(), destination.location(),
                FOOD, 4, priority, 1, 10, new Mission.Requirements(0, 0, 0), Mission.Status.PENDING);
        return new MissionScheduler.Job(mission,
                java.util.Optional.of(new StockReservations.Transfer(origin, destination)));
    }

    private void route(Planet from, Planet to) {
        graph.addRoute(new Route(from, to, 1, 1, 1, 1, 1, 0, 10, 0, true));
    }

    private static Spacecraft ship(String id, Planet location, long capacity, boolean operational) {
        return new Spacecraft(id, location, capacity, 40, 40, 10, 1, 0, 0, operational);
    }

    private static StockPoint stock(Planet location, long stock, long capacity, long consumption) {
        return new StockPoint(new Site(location, InventoryOwner.PLANET),
                Map.of(FOOD, new ResourceInventory(stock, capacity, 0, consumption, 1)));
    }
}
