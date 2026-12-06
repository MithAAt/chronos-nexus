package chronosnexus;

import java.util.Locale;

final class UncertaintyComparison {
    private UncertaintyComparison() {
    }

    static MissionUncertaintyPlanner.Comparison run() {
        var aster = new Planet("Aster");
        var borealis = new Planet("Borealis");
        var graph = new GalaxyGraph();
        graph.addRoute(new Route(aster, borealis, 2, 4, 2, 8, 3, 0.4, 10, 0.35, true));
        graph.addRoute(new Route(aster, borealis, 2, 6, 4, 12, 4, 0.1, 10, 0.02, true));
        var ship = new Spacecraft("S", aster, 10, 10, 10, 2, 1, 2, 0, true);
        var mission = new Mission("M", Mission.Type.RESUPPLY, aster, borealis, ResourceType.FOOD,
                3, 1, 1, 9, new Mission.Requirements(0, 0, 0), Mission.Status.PENDING);
        return new MissionUncertaintyPlanner(graph).compare(mission, ship, 0, 20_000, 1206).orElseThrow();
    }

    public static void main(String[] args) {
        var result = run();
        report("deterministic", result.deterministic());
        report("uncertainty-aware", result.uncertaintyAware());
    }

    private static void report(String policy, MissionUncertaintyPlanner.Candidate candidate) {
        var estimate = candidate.estimate();
        var times = estimate.successfulTrips().orElseThrow();
        System.out.printf(Locale.ROOT,
                "%s route=%d success=%.5f analytical=%.5f onTime=%.5f late=%.5f hours=%.4f delay=%.4f fuel=%s cost=%s%n",
                policy, candidate.delivery().segments().getFirst().id(), estimate.successProbability(),
                estimate.analyticalSuccess(), estimate.onTimeProbability(), estimate.lateArrivalProbability(),
                times.meanHours(), times.meanDelayHours(), candidate.fuelUsed(), candidate.nominalOperatingCost());
    }
}
