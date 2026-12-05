package chronosnexus;

import java.util.List;

/** Extends the synthetic resource scenario with a ship, a mission, and its related events. */
record SyntheticMissionScenario(SyntheticResourceScenario resources, Spacecraft spacecraft,
                                Mission mission, List<Event> events) {
    static SyntheticMissionScenario create() {
        var resources = SyntheticResourceScenario.create();
        Spacecraft craft = new Spacecraft("SC-1", resources.aster(), 80, 40, 30, 5, 0.97, 4, 2, true);
        Mission mission = new Mission("M-1", Mission.Type.RESUPPLY, resources.aster(),
                resources.colony().location(), ResourceType.FOOD, 25, 3, 0.8, 12,
                new Mission.Requirements(3, 0.90, 7), Mission.Status.PENDING);
        long routeId = resources.graph().getOutgoingIdentifiedRoutes(resources.station().location()).getFirst().id();
        var events = List.of(
                new Event(0, 0.3, new Event.MissionRequested(mission)),
                new Event(4, 0.8, new Event.RouteAvailabilityChanged(routeId, false)),
                new Event(5, 0.5, new Event.ResourceInventoryChanged(resources.colony().location(),
                        Event.InventoryOwner.COLONY, ResourceType.FOOD, new ResourceInventory(175, 500, 15, 40, 1))),
                new Event(6, 1, new Event.SpacecraftAvailabilityChanged(craft.id(), false, 6)),
                new Event(7, 0.7, new Event.MissionStatusChanged(mission.id(), Mission.Status.FAILED)));
        return new SyntheticMissionScenario(resources, craft, mission, events);
    }
}
