package chronosnexus;

import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.RandomAccess;
import java.util.Set;

public class GalaxyGraph {
    private final Map<Planet, List<IdentifiedRoute>> adjacencyList = new LinkedHashMap<>();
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
        List<IdentifiedRoute> outgoing = adjacencyList.get(route.source());
        int index = outgoing.size();
        outgoing.add(new IdentifiedRoute(routeId, route));
        routePositions.put(routeId, new RoutePosition(outgoing, index));
        lastRouteId = routeId;
        return routeId;
    }

    public Route getRoute(long routeId) {
        RoutePosition position = requireRoutePosition(routeId);
        return position.outgoing().get(position.index()).route();
    }

    /** Updates availability in place in the adjacency list. Unknown IDs are rejected. */
    public void setRouteAvailability(long routeId, boolean available) {
        RoutePosition position = requireRoutePosition(routeId);
        Route route = position.outgoing().get(position.index()).route();
        if (route.available() != available) {
            position.outgoing().set(position.index(),
                    new IdentifiedRoute(routeId, route.withAvailability(available)));
        }
    }

    void setRouteConstraints(long routeId, double risk, int maximumCapacity) {
        RoutePosition position = requireRoutePosition(routeId);
        Route route = position.outgoing().get(position.index()).route();
        if (Double.compare(route.risk(), risk) != 0 || route.maximumCapacity() != maximumCapacity) {
            Route revised = new Route(route.source(), route.destination(), route.distance(), route.travelTimeHours(),
                    route.minTravelTimeHours(), route.maxTravelTimeHours(), route.fuelCost(), risk,
                    maximumCapacity, route.failureProbability(), route.available());
            position.outgoing().set(position.index(), new IdentifiedRoute(routeId, revised));
        }
    }

    public Set<Planet> getPlanets() {
        return Collections.unmodifiableSet(adjacencyList.keySet());
    }

    /** Returns all outgoing routes, including blocked routes, in insertion order. */
    public List<Route> getOutgoingRoutes(Planet planet) {
        return Collections.unmodifiableList(new RouteView(getOutgoingIdentifiedRoutes(planet)));
    }

    /** Returns a read-only view of outgoing routes and their graph-local IDs. */
    public List<IdentifiedRoute> getOutgoingIdentifiedRoutes(Planet planet) {
        return Collections.unmodifiableList(adjacencyList.getOrDefault(planet, List.of()));
    }

    private RoutePosition requireRoutePosition(long routeId) {
        RoutePosition position = routePositions.get(routeId);
        if (position == null) {
            throw new IllegalArgumentException("Unknown route ID: " + routeId);
        }
        return position;
    }

    public record IdentifiedRoute(long id, Route route) {
    }

    private record RoutePosition(List<IdentifiedRoute> outgoing, int index) {
    }

    private static final class RouteView extends AbstractList<Route> implements RandomAccess {
        private final List<IdentifiedRoute> outgoing;

        private RouteView(List<IdentifiedRoute> outgoing) {
            this.outgoing = outgoing;
        }

        @Override
        public Route get(int index) {
            return outgoing.get(index).route();
        }

        @Override
        public int size() {
            return outgoing.size();
        }
    }
}
