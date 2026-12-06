package chronosnexus;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import chronosnexus.ResourceAllocator.Site;
import chronosnexus.ResourceAllocator.StockPoint;

/** Sequential, in-memory state for one event scenario. */
public final class EventProcessor {
    private final GalaxyGraph graph;
    private final Map<Planet, Planet> planets = new HashMap<>();
    private final Map<String, Spacecraft> fleet = new HashMap<>();
    private final Map<String, Mission> missions = new HashMap<>();
    private final Map<Planet, Colony> discoveredColonies = new HashMap<>();
    private final Set<Site> sites = new HashSet<>();
    private final Map<InventoryKey, InventorySnapshot> inventories = new HashMap<>();
    private long hour;

    public EventProcessor(GalaxyGraph graph, List<Spacecraft> ships, List<Mission> missions,
                          List<StockPoint> stocks, long startHour) {
        this.graph = Objects.requireNonNull(graph, "graph");
        if (startHour < 0) {
            throw new IllegalArgumentException("Start hour must be nonnegative");
        }
        hour = startHour;
        for (Planet planet : graph.getPlanets()) {
            planets.put(planet, planet);
            sites.add(new Site(planet, Event.InventoryOwner.PLANET));
        }
        for (Spacecraft ship : ships) {
            requirePlanet(ship.location());
            if (fleet.putIfAbsent(ship.id(), ship) != null) {
                throw new IllegalArgumentException("Duplicate spacecraft ID: " + ship.id());
            }
        }
        for (Mission mission : missions) {
            addMission(mission);
        }
        Set<Site> provided = new HashSet<>();
        for (StockPoint stock : stocks) {
            requirePlanet(stock.site().location());
            if (!provided.add(stock.site())) {
                throw new IllegalArgumentException("Duplicate stock point");
            }
            sites.add(stock.site());
            stock.resources().forEach((resource, inventory) ->
                    inventories.put(new InventoryKey(stock.site(), resource), new InventorySnapshot(inventory, hour)));
        }
        for (Planet planet : planets.values()) {
            var site = new Site(planet, Event.InventoryOwner.PLANET);
            if (!provided.contains(site)) {
                planet.resources().forEach((resource, inventory) ->
                        inventories.put(new InventoryKey(site, resource), new InventorySnapshot(inventory, hour)));
            }
        }
    }

    /** Stable ordering preserves input order among equal-hour events. Rejections do not advance time. */
    public List<Outcome> process(List<Event> events) {
        List<Outcome> results = new ArrayList<>();
        for (Event event : events.stream().sorted(Comparator.comparingLong(Event::hour)).toList()) {
            try {
                apply(event);
                results.add(new Outcome(event, true, ""));
            } catch (IllegalArgumentException error) {
                results.add(new Outcome(event, false, error.getMessage()));
            }
        }
        return List.copyOf(results);
    }

    public void apply(Event event) {
        Objects.requireNonNull(event, "event");
        if (event.hour() < hour) {
            throw new IllegalArgumentException("Event precedes the current simulation hour");
        }
        switch (event.change()) {
            case Event.RouteAvailabilityChanged change ->
                    graph.setRouteAvailability(change.routeId(), change.available());
            case Event.RouteRiskChanged change -> {
                Route route = graph.getRoute(change.routeId());
                graph.setRouteConstraints(change.routeId(), change.risk(), route.maximumCapacity());
            }
            case Event.RouteCapacityChanged change -> {
                Route route = graph.getRoute(change.routeId());
                graph.setRouteConstraints(change.routeId(), route.risk(), change.maximumCapacity());
            }
            case Event.SpacecraftAvailabilityChanged change -> {
                Spacecraft ship = require(fleet, change.spacecraftId(), "spacecraft");
                Spacecraft updated = new Spacecraft(ship.id(), ship.location(), ship.maximumCargoCapacity(),
                        ship.maximumFuelCapacity(), ship.currentFuel(), ship.speed(), ship.reliability(),
                        ship.operatingCostPerHour(), change.availableFromHour(), change.operational());
                fleet.put(ship.id(), updated);
            }
            case Event.ResourceInventoryChanged change -> {
                var site = new Site(change.location(), change.owner());
                if (!sites.contains(site)) {
                    throw new IllegalArgumentException("Unknown inventory owner: " + site);
                }
                inventories.put(new InventoryKey(site, change.resource()),
                        new InventorySnapshot(change.inventory(), event.hour()));
            }
            case Event.MissionRequested change -> addMission(change.mission());
            case Event.MissionStatusChanged change -> {
                Mission mission = require(missions, change.missionId(), "mission");
                if (!allowsTransition(mission.status(), change.status())) {
                    throw new IllegalArgumentException("Invalid mission status transition");
                }
                missions.put(mission.id(), revised(mission, mission.priority(), mission.deadlineHour(), change.status()));
            }
            case Event.MissionTermsChanged change -> {
                Mission mission = require(missions, change.missionId(), "mission");
                if (terminal(mission.status())) {
                    throw new IllegalArgumentException("Cannot change the terms of a terminal mission");
                }
                missions.put(mission.id(), revised(mission, change.priority(), change.deadlineHour(), mission.status()));
            }
            case Event.ColonyDiscovered change -> addColony(change.colony(), event.hour());
            case Event.PopulationChanged change -> {
                Planet planet = requirePlanet(change.planet());
                planets.put(planet, new Planet(planet.name(), change.population(), planet.resources(),
                        planet.technologyLevel(), planet.defenseLevel(), planet.strategicImportance(), planet.position()));
            }
        }
        hour = event.hour();
    }

    GalaxyGraph graph() {
        return graph;
    }

    List<Spacecraft> fleetSnapshot() {
        return List.copyOf(fleet.values());
    }

    List<Mission> missionsSnapshot() {
        return List.copyOf(missions.values());
    }

    Map<InventoryKey, InventorySnapshot> inventorySnapshots() {
        return Map.copyOf(inventories);
    }

    public long hour() {
        return hour;
    }

    public Route route(long id) {
        return graph.getRoute(id);
    }

    public Spacecraft spacecraft(String id) {
        return require(fleet, id, "spacecraft");
    }

    public Mission mission(String id) {
        return require(missions, id, "mission");
    }

    public Planet planet(Planet location) {
        return requirePlanet(location);
    }

    public InventorySnapshot inventory(InventoryKey key) {
        return require(inventories, key, "inventory");
    }

    public Colony discoveredColony(Planet location) {
        return require(discoveredColonies, location, "discovered colony");
    }

    private void addColony(Colony colony, long atHour) {
        var site = new Site(colony.location(), Event.InventoryOwner.COLONY);
        if (sites.contains(site)) {
            throw new IllegalArgumentException("Duplicate colony location");
        }
        graph.addPlanet(colony.location());
        planets.putIfAbsent(colony.location(), colony.location());
        discoveredColonies.put(colony.location(), colony);
        sites.add(site);
        sites.add(new Site(colony.location(), Event.InventoryOwner.PLANET));
        colony.resources().forEach((resource, inventory) ->
                inventories.put(new InventoryKey(site, resource), new InventorySnapshot(inventory, atHour)));
    }

    private void addMission(Mission mission) {
        requirePlanet(mission.origin());
        requirePlanet(mission.destination());
        if (missions.putIfAbsent(mission.id(), mission) != null) {
            throw new IllegalArgumentException("Duplicate mission ID: " + mission.id());
        }
    }

    private Planet requirePlanet(Planet location) {
        return require(planets, location, "location");
    }

    private static <K, V> V require(Map<K, V> entries, K key, String description) {
        V value = entries.get(key);
        if (value == null) {
            throw new IllegalArgumentException("Unknown " + description + ": " + key);
        }
        return value;
    }

    private static Mission revised(Mission mission, int priority, long deadline, Mission.Status status) {
        return new Mission(mission.id(), mission.type(), mission.origin(), mission.destination(),
                mission.cargoType(), mission.cargoAmount(), priority, mission.importance(), deadline,
                mission.requirements(), status);
    }

    private static boolean terminal(Mission.Status status) {
        return switch (status) {
            case COMPLETED, FAILED, CANCELLED -> true;
            default -> false;
        };
    }

    private static boolean allowsTransition(Mission.Status from, Mission.Status to) {
        if (from == to) {
            return true;
        }
        return switch (from) {
            case PENDING -> to == Mission.Status.SCHEDULED || to == Mission.Status.FAILED
                    || to == Mission.Status.CANCELLED;
            case SCHEDULED -> to == Mission.Status.PENDING || to == Mission.Status.IN_PROGRESS
                    || to == Mission.Status.FAILED || to == Mission.Status.CANCELLED;
            case IN_PROGRESS -> terminal(to);
            case COMPLETED, FAILED, CANCELLED -> false;
        };
    }

    public record Outcome(Event event, boolean applied, String rejectionReason) {
    }

    public record InventoryKey(Site site, ResourceType resource) {
    }

    public record InventorySnapshot(ResourceInventory inventory, long observedHour) {
    }
}
