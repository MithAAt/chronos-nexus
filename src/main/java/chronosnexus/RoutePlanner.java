package chronosnexus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.PriorityQueue;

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
        Objects.requireNonNull(origin, "origin");
        Objects.requireNonNull(destination, "destination");
        if (!graph.getPlanets().contains(origin) || !graph.getPlanets().contains(destination)) {
            throw new IllegalArgumentException("Both endpoints must be registered in the graph");
        }

        Map<Planet, Long> distances = new HashMap<>();
        Map<Planet, IdentifiedRoute> previous = new HashMap<>();
        PriorityQueue<Visit> frontier = new PriorityQueue<>(Comparator.comparingLong(Visit::distance));
        distances.put(origin, 0L);
        frontier.add(new Visit(origin, 0));

        while (!frontier.isEmpty()) {
            Visit current = frontier.remove();
            if (current.distance() != distances.get(current.planet())) {
                continue;
            }
            if (current.planet().equals(destination)) {
                return Optional.of(reconstruct(origin, destination, current.distance(), previous));
            }
            for (IdentifiedRoute edge : graph.getOutgoingIdentifiedRoutes(current.planet())) {
                Route route = edge.route();
                if (!route.available()) {
                    continue;
                }
                long candidate = current.distance() + route.distance();
                Planet next = route.destination();
                Long known = distances.get(next);
                if (known == null || candidate < known) {
                    distances.put(next, candidate);
                    previous.put(next, edge);
                    frontier.add(new Visit(next, candidate));
                }
            }
        }
        return Optional.empty();
    }

    private static Itinerary reconstruct(Planet origin, Planet destination, long distance,
                                         Map<Planet, IdentifiedRoute> previous) {
        List<IdentifiedRoute> segments = new ArrayList<>();
        for (Planet current = destination; !current.equals(origin); ) {
            IdentifiedRoute edge = previous.get(current);
            segments.add(edge);
            current = edge.route().source();
        }
        Collections.reverse(segments);
        return new Itinerary(segments, distance);
    }

    /** Immutable snapshot. Inspect the graph by segment ID for current availability. */
    public record Itinerary(List<IdentifiedRoute> segments, long totalDistance) {
        public Itinerary {
            segments = List.copyOf(segments);
        }
    }

    private record Visit(Planet planet, long distance) {
    }
}
