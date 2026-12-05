package chronosnexus;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;

import chronosnexus.GalaxyGraph.IdentifiedRoute;

public class RoutePlanner {
    private final GalaxyGraph graph;

    public RoutePlanner(GalaxyGraph graph) {
        this.graph = Objects.requireNonNull(graph, "graph");
    }

    /**
     * Finds a minimum-distance itinerary using currently available routes.
     * Returns empty for unreachable destinations and rejects unknown endpoints.
     */
    public Optional<Itinerary> shortestRoute(Planet origin, Planet destination) {
        return findRoute(origin, destination, 0L, route -> true,
                (distance, route) -> distance + route.distance())
                .map(result -> new Itinerary(result.segments(), result.cost()));
    }

    /** Minimizes the profile's additive score over currently usable routes. */
    public Optional<ScoredItinerary> bestRoute(Planet origin, Planet destination, RouteWeights weights) {
        Objects.requireNonNull(weights, "weights");
        return findRoute(origin, destination, BigDecimal.ZERO, edge -> weights.allows(edge.route()),
                (cost, route) -> cost.add(weights.score(route)))
                .map(result -> new ScoredItinerary(toItinerary(result), result.cost()));
    }

    Optional<Itinerary> constrainedRoute(Planet origin, Planet destination, Predicate<IdentifiedRoute> allows,
                                         Function<Route, BigDecimal> segmentCost) {
        return findRoute(origin, destination, BigDecimal.ZERO, allows,
                (cost, route) -> cost.add(segmentCost.apply(route))).map(RoutePlanner::toItinerary);
    }

    private static Itinerary toItinerary(SearchResult<?> result) {
        long distance = result.segments().stream().mapToLong(edge -> edge.route().distance()).sum();
        return new Itinerary(result.segments(), distance);
    }

    private <C extends Comparable<C>> Optional<SearchResult<C>> findRoute(
            Planet origin, Planet destination, C zero, Predicate<IdentifiedRoute> allows, BiFunction<C, Route, C> extend) {
        Objects.requireNonNull(origin, "origin");
        Objects.requireNonNull(destination, "destination");
        if (!graph.getPlanets().contains(origin) || !graph.getPlanets().contains(destination)) {
            throw new IllegalArgumentException("Both endpoints must be registered in the graph");
        }

        Map<Planet, C> costs = new HashMap<>();
        Map<Planet, IdentifiedRoute> previous = new HashMap<>();
        PriorityQueue<Visit<C>> frontier = new PriorityQueue<>(Comparator.comparing(Visit::cost));
        costs.put(origin, zero);
        frontier.add(new Visit<>(origin, zero));

        while (!frontier.isEmpty()) {
            Visit<C> current = frontier.remove();
            if (current.cost().compareTo(costs.get(current.planet())) != 0) {
                continue;
            }
            if (current.planet().equals(destination)) {
                return Optional.of(new SearchResult<>(reconstruct(origin, destination, previous), current.cost()));
            }
            for (IdentifiedRoute edge : graph.getOutgoingIdentifiedRoutes(current.planet())) {
                Route route = edge.route();
                if (!route.available() || !allows.test(edge)) {
                    continue;
                }
                C candidate = extend.apply(current.cost(), route);
                Planet next = route.destination();
                C known = costs.get(next);
                if (known == null || candidate.compareTo(known) < 0) {
                    costs.put(next, candidate);
                    previous.put(next, edge);
                    frontier.add(new Visit<>(next, candidate));
                }
            }
        }
        return Optional.empty();
    }

    private static List<IdentifiedRoute> reconstruct(Planet origin, Planet destination,
                                                     Map<Planet, IdentifiedRoute> previous) {
        List<IdentifiedRoute> segments = new ArrayList<>();
        for (Planet current = destination; !current.equals(origin); ) {
            IdentifiedRoute edge = previous.get(current);
            segments.add(edge);
            current = edge.route().source();
        }
        Collections.reverse(segments);
        return segments;
    }

    /** Immutable snapshot. Inspect the graph by segment ID for current availability. */
    public record Itinerary(List<IdentifiedRoute> segments, long totalDistance) {
        public Itinerary {
            segments = List.copyOf(segments);
        }
    }

    public record ScoredItinerary(Itinerary itinerary, BigDecimal totalScore) {
    }

    private record SearchResult<C>(List<IdentifiedRoute> segments, C cost) {
    }

    private record Visit<C>(Planet planet, C cost) {
    }
}
