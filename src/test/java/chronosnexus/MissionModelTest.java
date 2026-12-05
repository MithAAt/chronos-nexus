package chronosnexus;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MissionModelTest {
    private final Planet origin = new Planet("Aster");
    private final Planet destination = new Planet("Borealis");

    @Test
    void integratedScenarioResolvesAllEightEntitiesAndEventTargets() {
        var scenario = SyntheticMissionScenario.create();
        var resources = scenario.resources();
        Spacecraft craft = scenario.spacecraft();
        Mission mission = scenario.mission();
        List<Event> events = scenario.events();

        assertEquals(resources.aster(), craft.location());
        assertEquals(craft.location(), mission.origin());
        assertEquals(resources.colony().location(), mission.destination());
        assertTrue(resources.aster().resources().get(mission.cargoType()).stock() >= mission.cargoAmount());
        assertTrue(resources.colony().resources().containsKey(mission.cargoType()));
        assertTrue(craft.maximumCargoCapacity() >= mission.cargoAmount());
        assertTrue(craft.currentFuel() >= mission.requirements().minimumDepartureFuel());
        assertTrue(craft.speed() >= mission.requirements().minimumSpeed());
        assertTrue(craft.reliability() >= mission.requirements().minimumReliability());

        var itinerary = new RoutePlanner(resources.graph()).shortestRoute(mission.origin(), mission.destination())
                .orElseThrow();
        assertEquals(resources.station().location(), itinerary.segments().getFirst().route().destination());
        assertEquals(mission, assertInstanceOf(Event.MissionRequested.class, events.get(0).change()).mission());
        var closure = assertInstanceOf(Event.RouteAvailabilityChanged.class, events.get(1).change());
        assertEquals(itinerary.segments().getLast().id(), closure.routeId());
        assertEquals(mission.destination(), resources.graph().getRoute(closure.routeId()).destination());
        assertFalse(closure.available());
        assertTrue(resources.graph().getRoute(closure.routeId()).available());

        var stock = assertInstanceOf(Event.ResourceInventoryChanged.class, events.get(2).change());
        assertEquals(resources.colony().location(), stock.location());
        assertEquals(mission.cargoType(), stock.resource());
        assertEquals(Event.InventoryOwner.COLONY, stock.owner());
        assertEquals(craft.id(), assertInstanceOf(Event.SpacecraftAvailabilityChanged.class,
                events.get(3).change()).spacecraftId());
        assertEquals(mission.id(), assertInstanceOf(Event.MissionStatusChanged.class,
                events.get(4).change()).missionId());
    }

    @Test
    void spacecraftAvailabilityIncludesStartHourAndRequiresOperationalStatus() {
        Spacecraft craft = craft("SC-1", 0, 10, 10, 1, 1, 0, 4, true);
        assertFalse(craft.isAvailableAt(3));
        assertTrue(craft.isAvailableAt(4));
        assertFalse(craft("SC-2", 0, 0, 0, 1, 0, 0, 0, false).isAvailableAt(Long.MAX_VALUE));
        assertThrows(IllegalArgumentException.class, () -> craft.isAvailableAt(-1));
    }

    @Test
    void rejectsInvalidSpacecraftValues() {
        assertThrows(IllegalArgumentException.class, () -> craft(" ", 1, 10, 5, 1, 1, 0, 0, true));
        assertThrows(IllegalArgumentException.class, () -> craft("S", -1, 10, 5, 1, 1, 0, 0, true));
        assertThrows(IllegalArgumentException.class, () -> craft("S", 1, 10, 11, 1, 1, 0, 0, true));
        assertThrows(IllegalArgumentException.class, () -> craft("S", 1, -1, 0, 1, 1, 0, 0, true));
        assertThrows(IllegalArgumentException.class, () -> craft("S", 1, 10, -1, 1, 1, 0, 0, true));
        assertThrows(IllegalArgumentException.class, () -> craft("S", 1, Double.NaN, 0, 1, 1, 0, 0, true));
        assertThrows(IllegalArgumentException.class, () -> craft("S", 1, 10, 5, 0, 1, 0, 0, true));
        assertThrows(IllegalArgumentException.class, () -> craft("S", 1, 10, 5, 1, 1.1, 0, 0, true));
        assertThrows(IllegalArgumentException.class, () -> craft("S", 1, 10, 5, 1, 1, Double.POSITIVE_INFINITY, 0, true));
        assertThrows(IllegalArgumentException.class, () -> craft("S", 1, 10, 5, 1, 1, 0, -1, true));
        assertThrows(NullPointerException.class, () -> new Spacecraft("S", null, 1, 10, 5, 1, 1, 0, 0, true));
    }

    @Test
    void missionStoresZeroBoundariesAndRejectsInvalidInput() {
        Mission mission = mission("M", 0, 0, 1, 0);
        assertEquals(0, mission.cargoAmount());
        assertEquals(0, mission.deadlineHour());
        assertEquals(1, mission.importance());
        assertEquals(Mission.Status.PENDING, mission.status());
        assertThrows(IllegalArgumentException.class, () -> mission(" ", 1, 1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> mission("M", -1, 1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> mission("M", 1, -1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> mission("M", 1, 1, Double.NaN, 1));
        assertThrows(IllegalArgumentException.class, () -> mission("M", 1, 1, 1, -1));
        assertThrows(NullPointerException.class, () -> new Mission("M", Mission.Type.RESUPPLY, origin, null,
                ResourceType.FOOD, 1, 1, 1, 1, new Mission.Requirements(0, 0, 0), Mission.Status.PENDING));
    }

    @Test
    void validatesRequiredCapabilities() {
        assertEquals(1, new Mission.Requirements(1, 1, 0).minimumReliability());
        assertThrows(IllegalArgumentException.class, () -> new Mission.Requirements(-1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new Mission.Requirements(0, 1.01, 0));
        assertThrows(IllegalArgumentException.class, () -> new Mission.Requirements(0, 0, Double.POSITIVE_INFINITY));
    }

    @Test
    void validatesEventEnvelopeAndTypedChanges() {
        var risk = new Event.RouteRiskChanged(1, 1);
        assertEquals(risk, new Event(0, 0, risk).change());
        assertThrows(IllegalArgumentException.class, () -> new Event(-1, 0, risk));
        assertThrows(IllegalArgumentException.class, () -> new Event(0, 1.1, risk));
        assertThrows(NullPointerException.class, () -> new Event(0, 0, null));
        assertThrows(IllegalArgumentException.class, () -> new Event.RouteAvailabilityChanged(0, false));
        assertThrows(IllegalArgumentException.class, () -> new Event.RouteRiskChanged(1, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> new Event.SpacecraftAvailabilityChanged("S", true, -1));
        assertThrows(IllegalArgumentException.class, () -> new Event.MissionStatusChanged(" ", Mission.Status.FAILED));
        assertThrows(IllegalArgumentException.class, () -> new Event.PopulationChanged(origin, -1));
        assertThrows(NullPointerException.class, () -> new Event.ResourceInventoryChanged(origin,
                Event.InventoryOwner.PLANET, ResourceType.WATER, null));
        assertThrows(NullPointerException.class, () -> new Event.MissionRequested(null));
        assertThrows(NullPointerException.class, () -> new Event.ColonyDiscovered(null));
    }

    private Spacecraft craft(String id, long cargo, double maxFuel, double fuel, double speed,
                             double reliability, double cost, long hour, boolean operational) {
        return new Spacecraft(id, origin, cargo, maxFuel, fuel, speed, reliability, cost, hour, operational);
    }

    private Mission mission(String id, long cargo, int priority, double importance, long deadline) {
        return new Mission(id, Mission.Type.RESUPPLY, origin, destination, ResourceType.FOOD, cargo,
                priority, importance, deadline, new Mission.Requirements(0, 0, 0), Mission.Status.PENDING);
    }
}
