package chronosnexus;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;

import org.junit.jupiter.api.Test;

import chronosnexus.MinimumCostFlow.Cost;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MinimumCostFlowTest {
    @Test
    void givesPriorityPrecedenceOverArbitraryPrecisionTransportCost() {
        var edges = List.of(edge(0, 1, 1, "0", "0"), edge(1, 2, 1, "-0.000000000000000001", "999999999999999999"),
                edge(1, 2, 1, "0", "-999999999999999999"));
        var result = check(3, edges, 0, 2);
        assertEquals(1, result.flows[1]);
        assertEquals(0, result.flows[2]);
    }

    @Test
    void reverseArcsUndoAnEarlierChoiceAndExtractionUsesOnlyForwardFlow() {
        var network = new MinimumCostFlow(6);
        network.addArc(0, 1, 1, Cost.ZERO);
        network.addArc(0, 2, 1, Cost.ZERO);
        var abandoned = network.addArc(1, 3, 1, cost("0", "1"));
        var firstReplacement = network.addArc(1, 4, 1, cost("0", "2"));
        var secondReplacement = network.addArc(2, 3, 1, cost("0", "2"));
        var expensive = network.addArc(2, 4, 1, cost("0", "10"));
        network.addArc(3, 5, 1, Cost.ZERO);
        network.addArc(4, 5, 1, Cost.ZERO);
        network.solve(0, 5);
        assertEquals(0, abandoned.flow());
        assertEquals(0, expensive.flow());
        assertEquals(1, firstReplacement.flow());
        assertEquals(1, secondReplacement.flow());
        assertEquals(1, MinimumCostFlow.extract(network.findFlowPath(0, 5)));
        assertEquals(1, MinimumCostFlow.extract(network.findFlowPath(0, 5)));
        assertTrue(network.findFlowPath(0, 5).isEmpty());
    }

    @Test
    void respectsParallelCapacitiesAndExactTransportOrdering() {
        var result = check(3, List.of(edge(0, 1, 4, "0", "0"),
                edge(1, 2, 2, "0", "0.10000000000000000001"),
                edge(1, 2, 1, "0", "0.1"), edge(1, 2, 4, "0", "0.2")), 0, 2);
        assertEquals(4, result.value);
        assertEquals(0, cost("0", "0.50000000000000000002").compareTo(result.cost));
        assertEquals(2, result.flows[1]);
        assertEquals(1, result.flows[2]);
        assertEquals(1, result.flows[3]);
    }

    @Test
    void unreachableAndZeroCapacitySinksYieldZeroFlow() {
        assertEquals(0, check(3, List.of(edge(0, 1, 2, "-1", "0")), 0, 2).value);
        assertEquals(0, check(2, List.of(edge(0, 1, 0, "-1", "0")), 0, 1).value);
        assertEquals(0, check(2, List.of(), 0, 1).augmentations);
    }

    @Test
    void equalCostFlowIsDeterministicWithParallelArcs() {
        var edges = List.of(edge(0, 1, 1, "0", "0"), edge(1, 2, 1, "0", "1"),
                edge(1, 2, 1, "0", "1.00"));
        var result = check(3, edges, 0, 2);
        assertEquals(1, result.flows[1]);
        assertEquals(0, result.flows[2]);
    }

    @Test
    void rejectsReachableNegativeCycleBeforeMutatingTheFlow() {
        var network = new MinimumCostFlow(3);
        var arc = network.addArc(0, 1, 1, cost("-1", "0"));
        network.addArc(1, 0, 1, Cost.ZERO);
        network.addArc(1, 2, 1, Cost.ZERO);
        assertThrows(IllegalArgumentException.class, () -> network.solve(0, 2));
        assertEquals(0, arc.flow());
    }

    @Test
    void matchesBellmanFordOnReproducibleSmallGraphs() {
        compareCorpus();
    }

    public static void main(String[] args) {
        long[] counts = compareCorpus();
        System.out.println("solver,seed,graphs,relaxations,augmentations");
        System.out.printf("bellman_ford,2026,200,%d,%d%n", counts[0], counts[1]);
        System.out.printf("dijkstra_potentials,2026,200,%d,%d%n", counts[2], counts[3]);
    }

    private static long[] compareCorpus() {
        var random = new SplittableRandom(2026);
        long[] counts = new long[4];
        for (int sample = 0; sample < 200; sample++) {
            int vertices = random.nextInt(3, 9);
            var edges = new ArrayList<Edge>();
            int[] potential = random.ints(vertices, -4, 5).toArray();
            for (int i = 0; i < vertices * 3; i++) {
                int from = random.nextInt(vertices);
                int to = random.nextInt(vertices);
                if (from == to) {
                    continue;
                }
                // Potential differences telescope around cycles. The remaining
                // components are nonnegative, so no negative cycle can exist.
                int priority = random.nextInt(3) + potential[to] - potential[from];
                var price = new Cost(BigDecimal.valueOf(priority, 1), BigDecimal.valueOf(random.nextInt(100), 3));
                edges.add(new Edge(from, to, random.nextInt(4), price));
            }
            var baseline = bellmanFord(vertices, edges, 0, vertices - 1);
            var optimized = optimized(vertices, edges, 0, vertices - 1);
            assertEquivalent(baseline, optimized);
            counts[0] += baseline.relaxations;
            counts[1] += baseline.augmentations;
            counts[2] += optimized.relaxations;
            counts[3] += optimized.augmentations;
        }
        return counts;
    }

    private static Outcome check(int vertices, List<Edge> edges, int source, int sink) {
        var baseline = bellmanFord(vertices, edges, source, sink);
        var optimized = optimized(vertices, edges, source, sink);
        assertEquivalent(baseline, optimized);
        return optimized;
    }

    private static void assertEquivalent(Outcome baseline, Outcome optimized) {
        assertEquals(baseline.value, optimized.value);
        assertEquals(0, baseline.cost.compareTo(optimized.cost));
    }

    private static Outcome optimized(int vertices, List<Edge> edges, int source, int sink) {
        var network = new MinimumCostFlow(vertices);
        var arcs = edges.stream().map(e -> network.addArc(e.from, e.to, e.capacity, e.cost)).toList();
        var work = new MinimumCostFlow.Work();
        MinimumCostFlow.measureWork(work);
        try {
            network.solve(source, sink);
        } finally {
            MinimumCostFlow.stopMeasuringWork();
        }
        long[] flows = arcs.stream().mapToLong(MinimumCostFlow.Arc::flow).toArray();
        return outcome(vertices, edges, source, sink, flows, work.relaxations, work.augmentations);
    }

    private static Outcome bellmanFord(int vertices, List<Edge> edges, int source, int sink) {
        long[] remaining = new long[edges.size() * 2];
        var residual = new ArrayList<Edge>();
        for (Edge edge : edges) {
            remaining[residual.size()] = edge.capacity;
            residual.add(edge);
            residual.add(new Edge(edge.to, edge.from, 0, edge.cost.negate()));
        }
        long relaxations = 0;
        long augmentations = 0;
        while (true) {
            var distance = new Cost[vertices];
            int[] previous = new int[vertices];
            Arrays.fill(previous, -1);
            distance[source] = Cost.ZERO;
            for (int pass = 1; pass < vertices; pass++) {
                boolean changed = false;
                for (int i = 0; i < residual.size(); i++) {
                    Edge arc = residual.get(i);
                    if (remaining[i] == 0 || distance[arc.from] == null) {
                        continue;
                    }
                    relaxations++;
                    Cost candidate = distance[arc.from].add(arc.cost);
                    if (distance[arc.to] == null || candidate.compareTo(distance[arc.to]) < 0) {
                        changed = true;
                        distance[arc.to] = candidate;
                        previous[arc.to] = i;
                    }
                }
                if (!changed) {
                    break;
                }
            }
            if (previous[sink] < 0) {
                break;
            }
            long amount = Long.MAX_VALUE;
            for (int vertex = sink; vertex != source; vertex = residual.get(previous[vertex]).from) {
                amount = Math.min(amount, remaining[previous[vertex]]);
            }
            for (int vertex = sink; vertex != source; vertex = residual.get(previous[vertex]).from) {
                int index = previous[vertex];
                remaining[index] -= amount;
                remaining[index ^ 1] += amount;
            }
            augmentations++;
        }
        long[] flows = new long[edges.size()];
        for (int i = 0; i < flows.length; i++) {
            flows[i] = remaining[2 * i + 1];
        }
        return outcome(vertices, edges, source, sink, flows, relaxations, augmentations);
    }

    private static Outcome outcome(int vertices, List<Edge> edges, int source, int sink,
                                   long[] flows, long relaxations, long augmentations) {
        long[] balance = new long[vertices];
        var cost = Cost.ZERO;
        for (int i = 0; i < edges.size(); i++) {
            var edge = edges.get(i);
            long units = flows[i];
            assertTrue(units >= 0 && units <= edge.capacity);
            balance[edge.from] -= units;
            balance[edge.to] += units;
            var quantity = BigDecimal.valueOf(units);
            cost = cost.add(new Cost(edge.cost.priorityPenalty().multiply(quantity),
                    edge.cost.transport().multiply(quantity)));
        }
        for (int vertex = 0; vertex < vertices; vertex++) {
            if (vertex != source && vertex != sink) {
                assertEquals(0, balance[vertex]);
            }
        }
        assertEquals(-balance[source], balance[sink]);
        return new Outcome(balance[sink], cost, flows, relaxations, augmentations);
    }

    private static Edge edge(int from, int to, long capacity, String priority, String transport) {
        return new Edge(from, to, capacity, cost(priority, transport));
    }

    private static Cost cost(String priority, String transport) {
        return new Cost(new BigDecimal(priority), new BigDecimal(transport));
    }

    private record Edge(int from, int to, long capacity, Cost cost) {
    }

    private record Outcome(long value, Cost cost, long[] flows, long relaxations, long augmentations) {
    }
}
