package chronosnexus;

public class Main {
    public static void main(String[] args) {
        Planet aster = new Planet("Aster");
        Planet borealis = new Planet("Borealis");
        Planet cygnus = new Planet("Cygnus");
        Planet draco = new Planet("Draco");
        Planet elara = new Planet("Elara");

        GalaxyGraph galaxy = new GalaxyGraph();
        galaxy.addPlanet(aster);
        galaxy.addPlanet(borealis);
        galaxy.addPlanet(cygnus);
        galaxy.addPlanet(draco);
        galaxy.addPlanet(elara);

        // Synthetic demo metrics. The distances match the initial example.
        galaxy.addRoute(new Route(aster, borealis, 4, 3, 2, 4, 8, 0.08, 100, 0.02, true));
        galaxy.addRoute(new Route(aster, cygnus, 7, 5, 4, 7, 14, 0.14, 150, 0.05, true));
        galaxy.addRoute(new Route(borealis, cygnus, 2, 2, 1, 3, 4, 0.05, 80, 0.01, true));
        galaxy.addRoute(new Route(borealis, draco, 6, 5, 3, 6, 12, 0.11, 120, 0.03, true));
        galaxy.addRoute(new Route(cygnus, draco, 3, 2, 1, 4, 6, 0.09, 100, 0.02, true));
        galaxy.addRoute(new Route(cygnus, elara, 5, 4, 3, 6, 10, 0.13, 110, 0.04, true));
        galaxy.addRoute(new Route(draco, elara, 2, 1, 1, 2, 4, 0.04, 90, 0.01, true));

        for (Planet planet : galaxy.getPlanets()) {
            System.out.println(planet.name());
            for (Route route : galaxy.getOutgoingRoutes(planet)) {
                System.out.printf("  %s -> %s (%d)%n",
                        route.source().name(), route.destination().name(), route.distance());
            }
        }
    }
}
