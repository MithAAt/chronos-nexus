package chronosnexus;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

/** Exact 0/1 knapsack over a sparse frontier of nondominated cost-benefit states. */
public final class InfrastructureOptimizer {
    private static final int DEFAULT_STATE_LIMIT = 250_000;

    private final GalaxyGraph graph;
    private final int stateLimit;

    public InfrastructureOptimizer(GalaxyGraph graph) {
        this(graph, DEFAULT_STATE_LIMIT);
    }

    public InfrastructureOptimizer(GalaxyGraph graph, int stateLimit) {
        this.graph = Objects.requireNonNull(graph, "graph");
        if (stateLimit <= 0) {
            throw new IllegalArgumentException("State limit must be positive");
        }
        this.stateLimit = stateLimit;
    }

    public Plan optimize(List<InfrastructureCandidate> candidates, long budget) {
        if (budget < 0) {
            throw new IllegalArgumentException("Budget must be nonnegative");
        }

        Set<String> ids = new HashSet<>();
        Set<Planet> locations = graph.getPlanets();
        List<InfrastructureCandidate> eligible = new ArrayList<>();
        long remaining = budget;
        boolean allFit = true;
        BigInteger totalBenefit = BigInteger.ZERO;
        for (InfrastructureCandidate candidate : candidates) {
            if (!ids.add(candidate.id())) {
                throw new IllegalArgumentException("Duplicate infrastructure ID: " + candidate.id());
            }
            if (!locations.contains(candidate.location())) {
                throw new IllegalArgumentException("Infrastructure location is not in the galaxy");
            }
            if (candidate.constructionCost() > budget || candidate.strategicBenefit() == 0) {
                continue;
            }

            eligible.add(candidate);
            if (allFit && candidate.constructionCost() <= remaining) {
                remaining -= candidate.constructionCost();
                totalBenefit = totalBenefit.add(BigInteger.valueOf(candidate.strategicBenefit()));
            } else {
                allFit = false;
            }
        }
        if (allFit) {
            return new Plan(eligible, budget - remaining, totalBenefit, remaining);
        }

        TreeMap<Long, State> frontier = new TreeMap<>();
        frontier.put(0L, new State(BigInteger.ZERO, null, null));
        int statesCreated = 1;
        for (InfrastructureCandidate candidate : eligible) {
            long cost = candidate.constructionCost();
            BigInteger benefit = BigInteger.valueOf(candidate.strategicBenefit());
            TreeMap<Long, State> next = new TreeMap<>(frontier);
            for (var entry : frontier.headMap(budget - cost, true).entrySet()) {
                long newCost = entry.getKey() + cost;
                State previous = entry.getValue();
                BigInteger newBenefit = previous.benefit().add(benefit);
                State existing = next.get(newCost);
                if (existing == null || newBenefit.compareTo(existing.benefit()) > 0) {
                    if (statesCreated == stateLimit) {
                        throw new IllegalStateException("Exact knapsack exceeded the configured state limit: " + stateLimit);
                    }
                    next.put(newCost, new State(newBenefit, candidate, previous));
                    statesCreated++;
                }
            }
            prune(next);
            frontier = next;
        }
        return reconstruct(frontier.lastEntry(), budget);
    }

    private static void prune(TreeMap<Long, State> states) {
        BigInteger best = BigInteger.valueOf(-1);
        Iterator<State> iterator = states.values().iterator();
        while (iterator.hasNext()) {
            BigInteger benefit = iterator.next().benefit();
            if (benefit.compareTo(best) <= 0) {
                iterator.remove();
            } else {
                best = benefit;
            }
        }
    }

    private static Plan reconstruct(Map.Entry<Long, State> best, long budget) {
        List<InfrastructureCandidate> selected = new ArrayList<>();
        for (State state = best.getValue(); state.previous() != null; state = state.previous()) {
            selected.add(state.candidate());
        }
        Collections.reverse(selected);
        return new Plan(selected, best.getKey(), best.getValue().benefit(), budget - best.getKey());
    }

    public record Plan(List<InfrastructureCandidate> selected, long totalCost, BigInteger totalBenefit,
                       long remainingBudget) {
        public Plan {
            selected = List.copyOf(selected);
        }
    }

    private record State(BigInteger benefit, InfrastructureCandidate candidate, State previous) {
    }
}
