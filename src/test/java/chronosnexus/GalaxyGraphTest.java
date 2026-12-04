package chronosnexus;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertIterableEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GalaxyGraphTest {
    private final GalaxyGraph graph = new GalaxyGraph();
    private final Planet aster = new Planet("Aster");
    private final Planet borealis = new Planet("Borealis");
    private final Planet cygnus = new Planet("Cygnus");

    @Test
    void newGraphHasNoPlanets() {
        assertTrue(graph.getPlanets().isEmpty());
    }

    @Test
    void isolatedPlanetIsRegisteredWithoutOutgoingRoutes() {
        graph.addPlanet(aster);

        assertEquals(Set.of(aster), graph.getPlanets());
        assertTrue(graph.getOutgoingRoutes(aster).isEmpty());
    }

    @Test
    void unknownPlanetHasNoOutgoingRoutes() {
        graph.addRoute(new Route(aster, borealis, 4));

        assertTrue(graph.getOutgoingRoutes(cygnus).isEmpty());
        assertEquals(Set.of(aster, borealis), graph.getPlanets());
    }

    @Test
    void addingRouteRegistersBothPlanets() {
        graph.addRoute(new Route(aster, borealis, 4));

        assertEquals(Set.of(aster, borealis), graph.getPlanets());
    }

    @Test
    void routeIsStoredOnlyAtItsSourceWithTheOriginalDistance() {
        Route route = new Route(aster, borealis, 4);
        graph.addRoute(route);

        assertEquals(List.of(route), graph.getOutgoingRoutes(aster));
        assertTrue(graph.getOutgoingRoutes(borealis).isEmpty());
    }

    @Test
    void addingEqualPlanetKeepsOneEntryAndPreservesOutgoingRoutes() {
        Route route = new Route(aster, borealis, 4);
        graph.addRoute(route);
        Planet sameName = new Planet("Aster");

        graph.addPlanet(sameName);

        assertEquals(Set.of(aster, borealis), graph.getPlanets());
        assertEquals(List.of(route), graph.getOutgoingRoutes(sameName));
    }

    @Test
    void planetsAreReturnedInInsertionOrder() {
        graph.addPlanet(cygnus);
        graph.addRoute(new Route(aster, borealis, 4));

        assertIterableEquals(List.of(cygnus, aster, borealis), graph.getPlanets());
    }

    @Test
    void outgoingRoutesAreReturnedInInsertionOrder() {
        Route first = new Route(aster, cygnus, 7);
        Route second = new Route(aster, borealis, 4);
        graph.addRoute(first);
        graph.addRoute(second);

        assertIterableEquals(List.of(first, second), graph.getOutgoingRoutes(aster));
    }

    @Test
    void returnedCollectionsRejectDirectModification() {
        Route route = new Route(aster, borealis, 4);
        graph.addRoute(route);

        assertThrows(UnsupportedOperationException.class, () -> graph.getPlanets().remove(aster));
        assertThrows(UnsupportedOperationException.class, () -> graph.getOutgoingRoutes(aster).clear());
    }

    @Test
    void previouslyReturnedViewsReflectLaterAdditions() {
        graph.addPlanet(aster);
        Set<Planet> planets = graph.getPlanets();
        List<Route> outgoing = graph.getOutgoingRoutes(aster);
        Route route = new Route(aster, borealis, 4);

        graph.addRoute(route);

        assertEquals(Set.of(aster, borealis), planets);
        assertEquals(List.of(route), outgoing);
    }
}
