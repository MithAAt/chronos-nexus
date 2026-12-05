package chronosnexus;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InfrastructureOptimizerTest {
    private final Planet aster = new Planet("Aster");
    private final GalaxyGraph graph = new GalaxyGraph();

    InfrastructureOptimizerTest() {
        graph.addPlanet(aster);
    }

    @Test
    void beatsBenefitPerCostGreedyOnKnownOptimum() {
        var farm = candidate("farm", 10, 60);
        var hospital = new InfrastructureCandidate("hospital", aster, InfrastructureCandidate.Type.HOSPITAL,
                20, 100, Map.of(), 0, 0, 0);
        var station = new InfrastructureCandidate("station", aster, InfrastructureCandidate.Type.RESEARCH_STATION,
                30, 120, Map.of(), 0, 0, 0);
        var candidates = List.of(farm, hospital, station);
        var result = new InfrastructureOptimizer(graph).optimize(candidates, 50);

        assertEquals(List.of(hospital, station), result.selected());
        assertEquals(50, result.totalCost());
        assertEquals(0, result.remainingBudget());
        assertEquals(BigInteger.valueOf(220), result.totalBenefit());
        assertEquals(160, ratioGreedy(candidates, 50));
        assertEquals(List.of(aster), List.copyOf(graph.getPlanets()));
        assertTrue(aster.resources().isEmpty());
        assertThrows(UnsupportedOperationException.class, result.selected()::clear);
    }

    @Test
    void handlesEmptyBudgetAndFreeInvestmentsExactlyOnce() {
        var free = candidate("free", 0, 6);
        var result = new InfrastructureOptimizer(graph).optimize(
                List.of(candidate("paid", 1, 15), free, candidate("worthless", 0, 0)), 0);

        assertEquals(List.of(free), result.selected());
        assertEquals(BigInteger.valueOf(6), result.totalBenefit());
        assertEquals(0, result.totalCost());
    }

    @Test
    void handlesEmptyListAndUnaffordableCandidates() {
        var optimizer = new InfrastructureOptimizer(graph);
        assertEquals(10, optimizer.optimize(List.of(), 10).remainingBudget());
        var result = optimizer.optimize(List.of(candidate("large", 11, 20)), 10);
        assertTrue(result.selected().isEmpty());
        assertEquals(BigInteger.ZERO, result.totalBenefit());
        assertEquals(10, result.remainingBudget());
    }

    @Test
    void prefersLowerCostAtEqualBenefitAndReturnsRemainingBudget() {
        var lowCost = candidate("low-cost", 3, 9);
        var result = new InfrastructureOptimizer(graph).optimize(
                List.of(candidate("high-cost", 4, 9), lowCost), 5);

        assertEquals(List.of(lowCost), result.selected());
        assertEquals(2, result.remainingBudget());
    }

    @Test
    void supportsLargeBudgetsAndBenefitBeyondLongRange() {
        long budget = Long.MAX_VALUE;
        var expensive = candidate("expensive", budget - 2, Long.MAX_VALUE);
        var alternative = candidate("alternative", budget - 1, Long.MAX_VALUE);
        var small = candidate("small", 2, Long.MAX_VALUE);
        var result = new InfrastructureOptimizer(graph).optimize(List.of(expensive, alternative, small), budget);

        assertEquals(List.of(expensive, small), result.selected());
        assertEquals(budget, result.totalCost());
        assertEquals(BigInteger.valueOf(Long.MAX_VALUE).multiply(BigInteger.TWO), result.totalBenefit());
    }

    @Test
    void enforcesStateLimitAndCanUseFastPathWhenAllInvestmentsFit() {
        var optimizer = new InfrastructureOptimizer(graph, 1);
        var candidates = List.of(candidate("first", 3, 8), candidate("second", 4, 9));

        assertThrows(IllegalStateException.class, () -> optimizer.optimize(candidates, 4));
        assertEquals(candidates, optimizer.optimize(candidates, 7).selected());
    }

    @Test
    void rejectsDuplicateIdsEvenWhenCandidateIsUnaffordableAndRejectsUnknownLocations() {
        var optimizer = new InfrastructureOptimizer(graph);
        assertThrows(IllegalArgumentException.class, () -> optimizer.optimize(
                List.of(candidate("same", 1, 1), candidate("same", 99, 10)), 2));
        var outside = new InfrastructureCandidate("outside", new Planet("Draco"),
                InfrastructureCandidate.Type.SPACEPORT, 1, 2, Map.of(), 0, 0, 1);
        assertThrows(IllegalArgumentException.class, () -> optimizer.optimize(List.of(outside), 10));
        assertThrows(IllegalArgumentException.class, () -> optimizer.optimize(List.of(), -1));
        assertThrows(IllegalArgumentException.class, () -> new InfrastructureOptimizer(graph, 0));
    }

    @Test
    void validatesCandidateAndCopiesSignedImpactEstimates() {
        var impact = new java.util.HashMap<>(Map.of(ResourceType.FOOD, -5L));
        var candidate = new InfrastructureCandidate("hospital", aster, InfrastructureCandidate.Type.HOSPITAL,
                10, 20, impact, 50, -2, 3);
        impact.clear();
        assertEquals(Map.of(ResourceType.FOOD, -5L), candidate.dailyResourceImpact());
        assertEquals(50, candidate.populationImpact());
        assertEquals(-2, candidate.dailyEnergyImpact());
        assertEquals(3, candidate.constructionDays());
        assertThrows(IllegalArgumentException.class, () -> candidate(" ", 1, 1));
        assertThrows(IllegalArgumentException.class, () -> candidate("negative-cost", -1, 1));
        assertThrows(IllegalArgumentException.class, () -> candidate("negative-benefit", 1, -1));
        assertThrows(IllegalArgumentException.class, () -> new InfrastructureCandidate("invalid", aster,
                InfrastructureCandidate.Type.FACTORY, 1, 1, Map.of(), 0, 0, -1));
    }

    @Test
    void matchesExhaustiveEnumerationOnSeededSmallInstances() {
        var optimizer = new InfrastructureOptimizer(graph);
        Random random = new Random(706);
        for (int sample = 0; sample < 120; sample++) {
            List<InfrastructureCandidate> candidates = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                candidates.add(candidate("item-" + i, random.nextInt(12), random.nextInt(30)));
            }
            int budget = random.nextInt(40);
            long[] optimum = exhaustive(candidates, budget);
            var result = optimizer.optimize(candidates, budget);

            assertEquals(BigInteger.valueOf(optimum[0]), result.totalBenefit());
            assertEquals(optimum[1], result.totalCost());
            assertEquals(budget - optimum[1], result.remainingBudget());
            assertEquals(result.selected().size(), result.selected().stream().map(InfrastructureCandidate::id)
                    .distinct().count());
            assertEquals(result.totalCost(), result.selected().stream()
                    .mapToLong(InfrastructureCandidate::constructionCost).sum());
            assertEquals(result.totalBenefit().longValueExact(), result.selected().stream()
                    .mapToLong(InfrastructureCandidate::strategicBenefit).sum());
        }
    }

    private InfrastructureCandidate candidate(String id, long cost, long benefit) {
        return new InfrastructureCandidate(id, aster, InfrastructureCandidate.Type.FARM, cost, benefit,
                Map.of(), 0, 0, 0);
    }

    private static long ratioGreedy(List<InfrastructureCandidate> candidates, long budget) {
        long benefit = 0;
        var ordered = candidates.stream().sorted(Comparator.comparingDouble(
                (InfrastructureCandidate item) -> (double) item.strategicBenefit() / item.constructionCost())
                .reversed()).toList();
        for (var item : ordered) {
            if (item.constructionCost() <= budget) {
                budget -= item.constructionCost();
                benefit += item.strategicBenefit();
            }
        }
        return benefit;
    }

    private static long[] exhaustive(List<InfrastructureCandidate> candidates, long budget) {
        long bestBenefit = 0;
        long bestCost = 0;
        for (int subset = 0; subset < (1 << candidates.size()); subset++) {
            long cost = 0;
            long benefit = 0;
            for (int i = 0; i < candidates.size(); i++) {
                if ((subset & (1 << i)) != 0) {
                    cost += candidates.get(i).constructionCost();
                    benefit += candidates.get(i).strategicBenefit();
                }
            }
            if (cost <= budget && (benefit > bestBenefit || benefit == bestBenefit && cost < bestCost)) {
                bestBenefit = benefit;
                bestCost = cost;
            }
        }
        return new long[] {bestBenefit, bestCost};
    }
}
