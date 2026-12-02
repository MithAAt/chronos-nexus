package chronosnexus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class GalaxyGraph {
    private final Map<Planet, List<Route>> adjacencyList = new LinkedHashMap<>();

    public void addPlanet(Planet planet) {
        adjacencyList.putIfAbsent(planet, new ArrayList<>());
    }

    public void addRoute(Route route) {
        addPlanet(route.source());
        addPlanet(route.destination());
        adjacencyList.get(route.source()).add(route);
    }

    public Set<Planet> getPlanets() {
        return Collections.unmodifiableSet(adjacencyList.keySet());
    }

    public List<Route> getOutgoingRoutes(Planet planet) {
        return Collections.unmodifiableList(adjacencyList.getOrDefault(planet, List.of()));
    }
}
