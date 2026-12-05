package chronosnexus;

import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoutePlannerTest {
    private final GalaxyGraph graph = new GalaxyGraph();
    private final RoutePlanner planner = new RoutePlanner(graph);
    private final Planet aster = new Planet("Aster");
    private final Planet borealis = new Planet("Borealis");
    private final Planet cygnus = new Planet("Cygnus");

    @Test
    void findsCheapestItineraryAndReturnsSegmentsInOrder() {
        graph.addRoute(new Route(aster, cygnus, 10));
        long first = graph.addRoute(new Route(aster, borealis, 4));
        long second = graph.addRoute(new Route(borealis, cygnus, 2));

        var itinerary = planner.shortestRoute(aster, cygnus).orElseThrow();

        assertEquals(6L, itinerary.totalDistance());
        assertEquals(List.of(first, second), itinerary.segments().stream().map(edge -> edge.id()).toList());
        assertThrows(UnsupportedOperationException.class, itinerary.segments()::clear);
    }

    @Test
    void parallelRoutesRemainIdentifiableAfterBlockingAndReactivation() {
        Route route = new Route(aster, borealis, 4);
        long first = graph.addRoute(route);
        long second = graph.addRoute(route);
        graph.setRouteAvailability(first, false);

        var chosen = planner.shortestRoute(aster, borealis).orElseThrow().segments().getFirst();
        assertEquals(second, chosen.id());

        graph.setRouteAvailability(second, false);
        assertTrue(planner.shortestRoute(aster, borealis).isEmpty());
        assertTrue(chosen.route().available());
        assertFalse(graph.getRoute(chosen.id()).available());

        graph.setRouteAvailability(first, true);
        assertEquals(first, planner.shortestRoute(aster, borealis).orElseThrow().segments().getFirst().id());
    }

    @Test
    void doesNotTraverseRouteInReverse() {
        graph.addRoute(new Route(aster, borealis, 4));
        assertTrue(planner.shortestRoute(borealis, aster).isEmpty());
    }

    @Test
    void knownOriginEqualsDestinationEvenWithZeroCostCycle() {
        graph.addRoute(new Route(aster, borealis, 0));
        graph.addRoute(new Route(borealis, aster, 0));

        var itinerary = planner.shortestRoute(aster, aster).orElseThrow();
        assertEquals(0L, itinerary.totalDistance());
        assertTrue(itinerary.segments().isEmpty());
    }

    @Test
    void handlesZeroCostCyclesDuringSearch() {
        graph.addRoute(new Route(aster, borealis, 0));
        graph.addRoute(new Route(borealis, aster, 0));
        graph.addRoute(new Route(borealis, cygnus, 0));

        var itinerary = planner.shortestRoute(aster, cygnus).orElseThrow();
        assertEquals(0L, itinerary.totalDistance());
        assertEquals(2, itinerary.segments().size());
    }

    @Test
    void usesLongForDistanceBeyondIntRange() {
        graph.addRoute(new Route(aster, borealis, Integer.MAX_VALUE));
        graph.addRoute(new Route(borealis, cygnus, Integer.MAX_VALUE));
        assertEquals(2L * Integer.MAX_VALUE, planner.shortestRoute(aster, cygnus).orElseThrow().totalDistance());
    }

    @Test
    void rejectsUnknownEndpoints() {
        graph.addPlanet(aster);
        assertThrows(IllegalArgumentException.class, () -> planner.shortestRoute(aster, cygnus));
        assertThrows(IllegalArgumentException.class, () -> planner.shortestRoute(cygnus, aster));
    }

    @Test
    void matchesAllPairsReferenceOnSeededDirectedMultigraphs() {
        Random random = new Random(42021);
        List<Planet> planets = List.of(aster, borealis, cygnus, new Planet("Draco"), new Planet("Elara"));
        int size = planets.size();
        long unreachable = Long.MAX_VALUE;
        for (int sample = 0; sample < 30; sample++) {
            GalaxyGraph fixture = new GalaxyGraph();
            planets.forEach(fixture::addPlanet);
            long[][] reference = new long[size][size];
            for (int from = 0; from < size; from++) {
                java.util.Arrays.fill(reference[from], unreachable);
                reference[from][from] = 0;
            }
            for (int edge = 0; edge < 12; edge++) {
                int from = random.nextInt(size);
                int to = random.nextInt(size);
                int distance = random.nextInt(10);
                long id = fixture.addRoute(new Route(planets.get(from), planets.get(to), distance));
                boolean available = random.nextBoolean();
                fixture.setRouteAvailability(id, available);
                if (available) {
                    reference[from][to] = Math.min(reference[from][to], distance);
                }
            }
            for (int via = 0; via < size; via++) {
                for (int from = 0; from < size; from++) {
                    for (int to = 0; to < size; to++) {
                        if (reference[from][via] != unreachable && reference[via][to] != unreachable) {
                            reference[from][to] = Math.min(reference[from][to],
                                    reference[from][via] + reference[via][to]);
                        }
                    }
                }
            }
            RoutePlanner candidate = new RoutePlanner(fixture);
            for (int from = 0; from < size; from++) {
                for (int to = 0; to < size; to++) {
                    Planet origin = planets.get(from);
                    Planet destination = planets.get(to);
                    var result = candidate.shortestRoute(origin, destination);
                    assertEquals(reference[from][to],
                            result.map(RoutePlanner.Itinerary::totalDistance).orElse(unreachable));
                    result.ifPresent(itinerary -> {
                        Planet current = origin;
                        long distance = 0;
                        for (var segment : itinerary.segments()) {
                            assertEquals(segment.route(), fixture.getRoute(segment.id()));
                            assertTrue(segment.route().available());
                            assertEquals(current, segment.route().source());
                            current = segment.route().destination();
                            distance += segment.route().distance();
                        }
                        assertEquals(destination, current);
                        assertEquals(itinerary.totalDistance(), distance);
                    });
                }
            }
        }
    }
}
