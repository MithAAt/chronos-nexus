package chronosnexus;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import chronosnexus.CivilizationOptimizer.MissionOrder;
import chronosnexus.CivilizationOptimizer.RouteQuery;
import chronosnexus.CivilizationOptimizer.Scenario;
import chronosnexus.Event.InventoryOwner;
import chronosnexus.ResourceAllocator.Site;
import chronosnexus.ResourceAllocator.StockPoint;

/** An independent, repeatable demonstration and a fixture for integration tests. */
public final class CivilizationDemo {
    private CivilizationDemo() {
    }

    public static void main(String[] args) {
        Scenario scenario = scenario();
        var session = new CivilizationOptimizer().optimize(scenario);
        print("Before the closure", session.current());
        var update = session.apply(new Event(1, 0.8, new Event.RouteAvailabilityChanged(1, false)));
        System.out.printf("Repair: %s; recalculated=%d; reused=%d%n", update.repair().mode(),
                update.repair().metrics().recalculated(), update.repair().metrics().reused());
        print("After the closure", update.plan());
    }

    public static Scenario scenario() {
        var graph = new GalaxyGraph();
        var aster = new Planet("Aster");
        var borealis = new Planet("Borealis");
        var transit = new Planet("Transit");
        var draco = new Planet("Draco");
        var elara = new Planet("Elara");
        graph.addRoute(route(aster, borealis, 1, 0.2));
        graph.addRoute(route(aster, transit, 2, 0.02));
        graph.addRoute(route(transit, borealis, 2, 0.02));
        graph.addRoute(route(draco, elara, 1, 0));
        var ships = List.of(ship("alpha", aster), ship("beta", draco));
        var survey = new Mission("survey", Mission.Type.EXPLORATION, draco, elara, ResourceType.ENERGY,
                0, 1, 1, 10, new Mission.Requirements(0, 0, 0), Mission.Status.PENDING);
        var stocks = List.of(
                new StockPoint(new Site(aster, InventoryOwner.PLANET),
                        Map.of(ResourceType.FOOD, new ResourceInventory(10, 20, 0, 0, 1))),
                new StockPoint(new Site(borealis, InventoryOwner.COLONY),
                        Map.of(ResourceType.FOOD, new ResourceInventory(4, 10, 0, 10, 1))));
        var projects = List.of(
                new InfrastructureCandidate("farm", borealis, InfrastructureCandidate.Type.FARM,
                        4, 10, Map.of(ResourceType.FOOD, 2L), 0, 0, 3),
                new InfrastructureCandidate("lab", elara, InfrastructureCandidate.Type.RESEARCH_STATION,
                        3, 8, Map.of(), 0, 0, 2));
        return new Scenario(graph, ships, List.of(new MissionOrder(survey, Optional.empty())), stocks,
                List.of(ResourceType.FOOD), projects, 5, 0, 1,
                List.of(new RouteQuery(aster, borealis, new RouteWeights(0, 0, 1, 0, 20))),
                5_000, 1206, CivilizationScore.defaults());
    }

    private static Route route(Planet from, Planet to, int hours, double failure) {
        return new Route(from, to, hours, hours, hours, hours, 1, failure, 10, failure, true);
    }

    private static Spacecraft ship(String id, Planet location) {
        return new Spacecraft(id, location, 10, 10, 10, 2, 1, 2, 4, true);
    }

    private static void print(String label, CivilizationOptimizer.Plan plan) {
        System.out.printf("%s (hour %d): feasible=%d, priority=%d, projected shortage=%s, score=%s%n",
                label, plan.hour(), plan.feasibleMissions(), plan.coveredPriority(), plan.uncoveredShortage(),
                plan.score().stripTrailingZeros().toPlainString());
        System.out.printf("  Investments proposed: %s (cost %d, remaining %d)%n",
                plan.investments().selected().stream().map(InfrastructureCandidate::id).toList(),
                plan.investments().totalCost(), plan.investments().remainingBudget());
        System.out.printf("  Observed completed=%d, failed=%d%n", plan.observedCompleted(), plan.observedFailed());
        for (var assignment : plan.schedule().scheduled()) {
            System.out.printf("  Planned %s with %s: routes=%s departure=%d arrival=%d%n", assignment.mission().id(),
                    assignment.spacecraftId(), assignment.delivery().segments().stream().map(edge -> edge.id()).toList(),
                    assignment.departureHour(), assignment.arrivalHour());
        }
        for (var risk : plan.projections()) {
            System.out.printf(java.util.Locale.ROOT, "  Estimated %s: success=%.4f on-time=%.4f%n", risk.missionId(),
                    risk.estimate().successProbability(), risk.estimate().onTimeProbability());
        }
        System.out.printf("  Operating cost=%s, route risk=%s%n",
                plan.scoreMetrics().getOrDefault(CivilizationScore.Term.TRANSPORTATION_COST, java.math.BigDecimal.ZERO),
                plan.scoreMetrics().getOrDefault(CivilizationScore.Term.RISK, java.math.BigDecimal.ZERO));
    }
}
