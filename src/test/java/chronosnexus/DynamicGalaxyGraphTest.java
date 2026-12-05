package chronosnexus;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DynamicGalaxyGraphTest {
    private final GalaxyGraph graph = new GalaxyGraph();
    private final Planet aster = new Planet("Aster");
    private final Planet borealis = new Planet("Borealis");

    @Test
    void blocksAndReactivatesRouteWithoutChangingMetricsOrOrder() {
        Route before = new Route(aster, new Planet("Cygnus"), 7);
        Route target = new Route(aster, borealis, 15, 10, 8, 15, 25, 0.12, 500, 0.04, true);
        Route after = new Route(aster, new Planet("Draco"), 6);
        graph.addRoute(before);
        long routeId = graph.addRoute(target);
        graph.addRoute(after);
        List<Route> outgoing = graph.getOutgoingRoutes(aster);
        List<Planet> planetOrder = List.copyOf(graph.getPlanets());

        graph.setRouteAvailability(routeId, false);

        Route blocked = new Route(aster, borealis, 15, 10, 8, 15, 25, 0.12, 500, 0.04, false);
        assertEquals(blocked, graph.getRoute(routeId));
        assertEquals(List.of(before, blocked, after), outgoing);
        assertTrue(target.available());

        graph.setRouteAvailability(routeId, true);

        assertEquals(target, graph.getRoute(routeId));
        assertEquals(List.of(before, target, after), outgoing);
        assertEquals(planetOrder, List.copyOf(graph.getPlanets()));
        assertTrue(graph.getOutgoingRoutes(borealis).isEmpty());
    }

    @Test
    void identicalParallelRoutesHaveIndependentAvailability() {
        Route route = new Route(aster, borealis, 4);
        long first = graph.addRoute(route);
        long second = graph.addRoute(route);
        Route reverse = new Route(borealis, aster, 4);
        graph.addRoute(reverse);

        assertNotEquals(first, second);
        graph.setRouteAvailability(second, false);
        graph.setRouteAvailability(second, false);

        assertTrue(graph.getRoute(first).available());
        assertFalse(graph.getRoute(second).available());
        assertEquals(List.of(route, graph.getRoute(second)), graph.getOutgoingRoutes(aster));
        assertEquals(List.of(reverse), graph.getOutgoingRoutes(borealis));
    }

    @Test
    void initiallyBlockedRouteCanBeActivated() {
        Route blocked = new Route(aster, borealis, 4, 2, 1, 3, 5, 0, 10, 0, false);
        long routeId = graph.addRoute(blocked);

        assertFalse(graph.getRoute(routeId).available());
        graph.setRouteAvailability(routeId, true);

        assertTrue(graph.getOutgoingRoutes(aster).getFirst().available());
    }

    @Test
    void rejectsUnknownIdWithoutChangingExistingRoutes() {
        Route route = new Route(aster, borealis, 4);
        graph.addRoute(route);

        assertThrows(IllegalArgumentException.class, () -> graph.getRoute(0));
        assertThrows(IllegalArgumentException.class, () -> graph.setRouteAvailability(0, false));
        assertEquals(List.of(route), graph.getOutgoingRoutes(aster));
    }
}
