package chronosnexus;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import chronosnexus.EventProcessor.InventoryKey;
import chronosnexus.PlanInvalidationDetector.Dependencies;
import chronosnexus.ResourceAllocator.Site;

/** Reverse lookups into one accepted schedule. */
final class ReplanningIndex {
    private final Map<Long, Set<String>> routes = new HashMap<>();
    private final Map<String, Set<String>> ships = new HashMap<>();
    private final Map<InventoryKey, Set<String>> inventories = new HashMap<>();
    private final Map<String, Set<String>> successors = new HashMap<>();
    private final Set<String> missions = new HashSet<>();

    ReplanningIndex(List<Dependencies> dependencies) {
        for (Dependencies entry : dependencies) {
            String id = entry.missionId();
            missions.add(id);
            entry.routeIds().forEach(route -> add(routes, route, id));
            add(ships, entry.spacecraftId(), id);
            entry.originInventory().ifPresent(key -> add(inventories, key, id));
            entry.destinationInventory().ifPresent(key -> add(inventories, key, id));
            entry.previousMissionId().ifPresent(previous -> add(successors, previous, id));
        }
    }

    Set<String> directlyAffected(Event.Change change) {
        return Set.copyOf(switch (change) {
            case Event.RouteAvailabilityChanged route -> routes.getOrDefault(route.routeId(), Set.of());
            case Event.RouteRiskChanged route -> routes.getOrDefault(route.routeId(), Set.of());
            case Event.RouteCapacityChanged route -> routes.getOrDefault(route.routeId(), Set.of());
            case Event.SpacecraftAvailabilityChanged ship -> ships.getOrDefault(ship.spacecraftId(), Set.of());
            case Event.ResourceInventoryChanged stock -> inventories.getOrDefault(
                    new InventoryKey(new Site(stock.location(), stock.owner()), stock.resource()), Set.of());
            case Event.MissionRequested mission -> Set.of(mission.mission().id());
            case Event.MissionStatusChanged mission -> missionIfIndexed(mission.missionId());
            case Event.MissionTermsChanged mission -> missionIfIndexed(mission.missionId());
            case Event.ColonyDiscovered ignored -> Set.of();
            case Event.PopulationChanged ignored -> Set.of();
        });
    }

    Set<String> propagate(Set<String> invalid) {
        Set<String> affected = new HashSet<>(invalid);
        ArrayDeque<String> queue = new ArrayDeque<>(invalid);
        while (!queue.isEmpty()) {
            for (String next : successors.getOrDefault(queue.remove(), Set.of())) {
                if (affected.add(next)) {
                    queue.add(next);
                }
            }
        }
        return affected;
    }

    private Set<String> missionIfIndexed(String id) {
        return missions.contains(id) ? Set.of(id) : Set.of();
    }

    private static <K> void add(Map<K, Set<String>> index, K key, String mission) {
        index.computeIfAbsent(key, ignored -> new HashSet<>()).add(mission);
    }
}
