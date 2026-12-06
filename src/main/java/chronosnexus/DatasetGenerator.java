package chronosnexus;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.SplittableRandom;

import chronosnexus.CivilizationOptimizer.MissionOrder;
import chronosnexus.CivilizationOptimizer.RouteQuery;
import chronosnexus.CivilizationOptimizer.Scenario;
import chronosnexus.CivilizationOptimizer.Shipment;
import chronosnexus.Event.InventoryOwner;
import chronosnexus.ResourceAllocator.Site;
import chronosnexus.ResourceAllocator.StockPoint;

import static chronosnexus.ResourceType.FOOD;
import static chronosnexus.ResourceType.WATER;

/** Generates an in-memory scenario without storing datasets in the repository. */
public final class DatasetGenerator {
    public enum Size {
        SMALL(100, 500, 50), MEDIUM(1_000, 10_000, 500),
        LARGE(10_000, 100_000, 5_000), EXTREME(100_000, 1_000_000, 50_000);

        private final int planets;
        private final int routes;
        private final int missions;

        Size(int planets, int routes, int missions) {
            this.planets = planets;
            this.routes = routes;
            this.missions = missions;
        }

        public int planets() {
            return planets;
        }

        public int routes() {
            return routes;
        }

        public int missions() {
            return missions;
        }
    }

    public Dataset generate(Size size, long seed, int trials) {
        Objects.requireNonNull(size, "size");
        if (trials <= 0) {
            throw new IllegalArgumentException("Trials must be positive");
        }
        var random = new SplittableRandom(seed);
        var graph = new GalaxyGraph();
        var sites = new ArrayList<Site>(size.planets());
        var stocks = new ArrayList<StockPoint>(size.planets());
        for (int i = 0; i < size.planets(); i++) {
            boolean donor = i % 2 == 0;
            var resources = Map.of(
                    FOOD, donor ? new ResourceInventory(20, 35, 2, 1, 0.5)
                                : new ResourceInventory(3, 12, 0, 7, 0.8),
                    WATER, new ResourceInventory(8, 20, 2, 2, 0.5));
            var planet = new Planet("P-" + i, random.nextLong(100, 10_000), resources,
                    random.nextDouble(), random.nextDouble(), random.nextDouble(),
                    new GalaxyPosition(random.nextDouble(1_000), random.nextDouble(1_000), random.nextDouble(1_000)));
            graph.addPlanet(planet);
            var site = new Site(planet, InventoryOwner.PLANET);
            sites.add(site);
            stocks.add(new StockPoint(site, resources));
        }
        for (int i = 0; i < size.routes(); i++) {
            int from = i % size.planets();
            int layer = i / size.planets();
            int hop = layer / 2 + 1;
            int to = Math.floorMod(from + (layer % 2 == 0 ? hop : -hop), size.planets());
            int hours = layer == 0 ? 1 : random.nextInt(2, 6);
            double failure = random.nextDouble(0.03);
            graph.addRoute(new Route(sites.get(from).location(), sites.get(to).location(), hours,
                    hours, hours * 0.5, hours * 1.5, random.nextInt(1, 4), failure,
                    random.nextInt(8, 21), failure, true));
        }

        var fleet = new ArrayList<Spacecraft>();
        for (int i = 0; i < Math.max(2, size.planets() / 50); i++) {
            fleet.add(new Spacecraft("S-" + i, sites.get(i * 50).location(), 10, 50, 50,
                    2, 0.98, 2, 6, true));
        }
        var missions = new ArrayList<MissionOrder>(size.missions());
        var unrestricted = new Mission.Requirements(0, 0, 0);
        for (int i = 0; i < size.missions(); i++) {
            int from = i == 0 ? 0 : 2 * random.nextInt(size.planets() / 2);
            Site origin = sites.get(from);
            Site destination = sites.get(from + 1);
            boolean cargo = i % 4 == 0;
            var mission = new Mission("M-" + i, cargo ? Mission.Type.RESUPPLY : Mission.Type.EXPLORATION,
                    origin.location(), destination.location(), FOOD, cargo ? random.nextInt(1, 5) : 0,
                    i == 0 ? 2_000 : random.nextInt(1, 30), 0.5, random.nextInt(12, 25),
                    unrestricted, Mission.Status.PENDING);
            missions.add(new MissionOrder(mission, cargo ? Optional.of(new Shipment(origin, destination)) : Optional.empty()));
        }

        var investments = new ArrayList<InfrastructureCandidate>();
        for (int i = 0; i < 20; i++) {
            investments.add(new InfrastructureCandidate("I-" + i, sites.get(i).location(),
                    i % 2 == 0 ? InfrastructureCandidate.Type.FARM : InfrastructureCandidate.Type.RESEARCH_STATION,
                    random.nextInt(1, 15), random.nextInt(1, 35), Map.of(), 0, 0, 2));
        }
        var events = List.of(
                new Event(1, 1, new Event.RouteAvailabilityChanged(1, false)),
                new Event(2, 0.5, new Event.ResourceInventoryChanged(sites.getFirst().location(),
                        InventoryOwner.PLANET, FOOD, new ResourceInventory(2, 35, 1, 1, 0.5))),
                new Event(3, 1, new Event.SpacecraftAvailabilityChanged("S-0", false, 12)),
                new Event(4, 0.5, new Event.MissionTermsChanged("M-0", 2_100, 10)),
                new Event(5, 0, new Event.RouteAvailabilityChanged(1, true)));
        var scenario = new Scenario(graph, fleet, missions, stocks, List.of(FOOD, WATER), investments, 40,
                0, 1, List.of(new RouteQuery(sites.getFirst().location(), sites.get(1).location(),
                        new RouteWeights(1, 1, 1, 1, 1))), trials, seed, CivilizationScore.defaults());
        return new Dataset(size, seed, scenario, events);
    }

    public record Dataset(Size size, long seed, Scenario scenario, List<Event> events) {
        public Dataset {
            events = List.copyOf(events);
        }
    }
}
