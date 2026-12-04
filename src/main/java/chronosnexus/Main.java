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

        galaxy.addRoute(new Route(aster, borealis, 4));
        galaxy.addRoute(new Route(aster, cygnus, 7));
        galaxy.addRoute(new Route(borealis, cygnus, 2));
        galaxy.addRoute(new Route(borealis, draco, 6));
        galaxy.addRoute(new Route(cygnus, draco, 3));
        galaxy.addRoute(new Route(cygnus, elara, 5));
        galaxy.addRoute(new Route(draco, elara, 2));

        for (Planet planet : galaxy.getPlanets()) {
            System.out.println(planet.name());
            for (Route route : galaxy.getOutgoingRoutes(planet)) {
                System.out.printf("  %s -> %s (%d)%n",
                        route.source().name(), route.destination().name(), route.distance());
            }
        }
    }
}
