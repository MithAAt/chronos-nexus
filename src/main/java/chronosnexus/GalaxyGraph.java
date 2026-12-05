package chronosnexus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class GalaxyGraph {
    private final Map<Planet, List<Route>> adjacencyList = new LinkedHashMap<>();
    private final Map<Long, RoutePosition> routePositions = new HashMap<>();
    private long lastRouteId;

    public void addPlanet(Planet planet) {
        adjacencyList.computeIfAbsent(planet, key -> new ArrayList<>());
    }

    /** Adds a directed route and returns its graph-local ID. */
    public long addRoute(Route route) {
        long routeId = Math.incrementExact(lastRouteId);
        addPlanet(route.source());
        addPlanet(route.destination());
        List<Route> outgoing = adjacencyList.get(route.source());
        int index = outgoing.size();
        outgoing.add(route);
        routePositions.put(routeId, new RoutePosition(outgoing, index));
        lastRouteId = routeId;
        return routeId;
    }

    public Route getRoute(long routeId) {
        RoutePosition position = requireRoutePosition(routeId);
        return position.outgoing().get(position.index());
    }

    /** Updates availability in place in the adjacency list. Unknown IDs are rejected. */
    public void setRouteAvailability(long routeId, boolean available) {
        RoutePosition position = requireRoutePosition(routeId);
        Route route = position.outgoing().get(position.index());
        if (route.available() != available) {
            position.outgoing().set(position.index(), route.withAvailability(available));
        }
    }

    public Set<Planet> getPlanets() {
        return Collections.unmodifiableSet(adjacencyList.keySet());
    }

    /** Returns all outgoing routes, including blocked routes, in insertion order. */
    public List<Route> getOutgoingRoutes(Planet planet) {
        return Collections.unmodifiableList(adjacencyList.getOrDefault(planet, List.of()));
    }

    private RoutePosition requireRoutePosition(long routeId) {
        RoutePosition position = routePositions.get(routeId);
        if (position == null) {
            throw new IllegalArgumentException("Unknown route ID: " + routeId);
        }
        return position;
    }

    private record RoutePosition(List<Route> outgoing, int index) {
    }
}
