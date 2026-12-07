package chronosnexus;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

/** Successive shortest augmenting paths over a residual network. */
final class MinimumCostFlow {
    private final List<List<Arc>> outgoing = new ArrayList<>();
    private static final ThreadLocal<Work> MEASURED_WORK = new ThreadLocal<>();
    private boolean hasNegativeForwardCost;

    MinimumCostFlow(int vertexCount) {
        for (int i = 0; i < vertexCount; i++) {
            outgoing.add(new ArrayList<>());
        }
    }

    Arc addArc(int from, int to, long capacity, Cost cost) {
        Arc forward = new Arc(from, to, capacity, cost, true);
        Arc reverse = new Arc(to, from, 0, cost.negate(), false);
        forward.reverse = reverse;
        reverse.reverse = forward;
        outgoing.get(from).add(forward);
        outgoing.get(to).add(reverse);
        hasNegativeForwardCost |= capacity > 0 && cost.compareTo(Cost.ZERO) < 0;
        return forward;
    }

    void solve(int source, int sink) {
        if (source == sink) {
            return;
        }
        Work work = MEASURED_WORK.get();
        Cost[] potential = initialPotentials(source, work);
        var search = new Search(outgoing.size(), sink);
        while (search.findPath(source, potential, work)) {
            long amount = Long.MAX_VALUE;
            for (int vertex = sink; vertex != source;) {
                Arc arc = search.previous[vertex];
                amount = Math.min(amount, arc.remaining);
                vertex = arc.from;
            }
            for (int vertex = sink; vertex != source;) {
                Arc arc = search.previous[vertex];
                arc.remaining -= amount;
                arc.reverse.remaining += amount;
                vertex = arc.from;
            }
            if (work != null) {
                work.augmentations++;
            }
        }
    }

    static void measureWork(Work work) {
        MEASURED_WORK.set(work);
    }

    static void stopMeasuringWork() {
        MEASURED_WORK.remove();
    }

    static final class Work {
        volatile long relaxations;
        volatile long augmentations;
    }

    List<Arc> findFlowPath(int source, int sink) {
        Arc[] previous = new Arc[outgoing.size()];
        boolean[] visited = new boolean[outgoing.size()];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        queue.add(source);
        visited[source] = true;
        while (!queue.isEmpty() && !visited[sink]) {
            for (Arc arc : outgoing.get(queue.remove())) {
                if (arc.forward && !visited[arc.to] && arc.flow() > 0) {
                    previous[arc.to] = arc;
                    visited[arc.to] = true;
                    queue.add(arc.to);
                }
            }
        }
        return path(source, sink, previous);
    }

    static long extract(List<Arc> path) {
        long amount = path.stream().mapToLong(Arc::flow).min().orElseThrow();
        for (Arc arc : path) {
            arc.reverse.remaining -= amount;
            arc.remaining += amount;
        }
        return amount;
    }

    private Cost[] initialPotentials(int source, Work work) {
        int size = outgoing.size();
        var distance = new Cost[size];
        if (hasNegativeForwardCost) {
            distance[source] = Cost.ZERO;
            long relaxations = 0;
            for (int pass = 0; pass < size; pass++) {
                boolean changed = false;
                for (int from = 0; from < size; from++) {
                    if (distance[from] == null) {
                        continue;
                    }
                    for (Arc arc : outgoing.get(from)) {
                        if (arc.remaining == 0) {
                            continue;
                        }
                        relaxations++;
                        Cost candidate = distance[from].add(arc.cost);
                        if (distance[arc.to] == null || candidate.compareTo(distance[arc.to]) < 0) {
                            distance[arc.to] = candidate;
                            changed = true;
                        }
                    }
                }
                if (!changed) {
                    break;
                }
                if (pass == size - 1) {
                    throw new IllegalArgumentException("Reachable negative-cost cycle in the initial network");
                }
            }
            if (work != null) {
                work.relaxations += relaxations;
            }
        }
        Arrays.setAll(distance, index -> distance[index] == null ? Cost.ZERO : distance[index]);
        return distance;
    }

    private final class Search {
        private final int sink;
        private final Arc[] previous;
        private final Cost[] originalDistance;
        private final int[] settled;
        private final PriorityQueue<Label> queue = new PriorityQueue<>(
                Comparator.comparing(Label::reducedDistance).thenComparingInt(Label::tieOrder));

        Search(int size, int sink) {
            this.sink = sink;
            previous = new Arc[size];
            originalDistance = new Cost[size];
            settled = new int[size];
        }

        boolean findPath(int source, Cost[] potential, Work work) {
            // Stop when the sink is settled. Compare labels by the reduced distance
            // minus p(source), a constant for this search.
            queue.clear();
            Arrays.fill(originalDistance, null);
            originalDistance[source] = Cost.ZERO;
            queue.add(new Label(source, Cost.ZERO, Cost.ZERO.subtract(potential[source]), source));
            int count = 0;
            long relaxations = 0;
            while (!queue.isEmpty()) {
                Label label = queue.remove();
                int from = label.vertex;
                if (originalDistance[from] != label.originalDistance) {
                    continue;
                }
                if (from == sink) {
                    queue.clear();
                    // Equivalent to p += min(d(v), d(sink)) up to a common shift.
                    // Unsettled vertices (including unreachable ones) keep their potential.
                    for (int i = 0; i < count; i++) {
                        int vertex = settled[i];
                        potential[vertex] = originalDistance[vertex].subtract(label.reducedDistance);
                    }
                    if (work != null) {
                        work.relaxations += relaxations;
                    }
                    return true;
                }
                settled[count++] = from;
                for (Arc arc : outgoing.get(from)) {
                    if (arc.remaining == 0) {
                        continue;
                    }
                    relaxations++;
                    // At a fixed destination, comparing original costs gives the same
                    // ordering as comparing reduced costs. Reweight only improved labels.
                    Cost candidate = label.originalDistance.add(arc.cost);
                    if (originalDistance[arc.to] == null || candidate.compareTo(originalDistance[arc.to]) < 0) {
                        previous[arc.to] = arc;
                        originalDistance[arc.to] = candidate;
                        queue.add(new Label(arc.to, candidate, candidate.subtract(potential[arc.to]),
                                arc.to == sink ? -1 : arc.to));
                    }
                }
            }
            if (work != null) {
                work.relaxations += relaxations;
            }
            return false;
        }
    }

    private record Label(int vertex, Cost originalDistance, Cost reducedDistance, int tieOrder) {
    }

    private static List<Arc> path(int source, int sink, Arc[] previous) {
        if (previous[sink] == null) {
            return List.of();
        }
        List<Arc> path = new ArrayList<>();
        for (int vertex = sink; vertex != source; ) {
            Arc arc = previous[vertex];
            path.add(arc);
            vertex = arc.from;
        }
        Collections.reverse(path);
        return path;
    }

    static final class Arc {
        private final int from;
        private final int to;
        private final Cost cost;
        private final boolean forward;
        private Arc reverse;
        private long remaining;

        private Arc(int from, int to, long remaining, Cost cost, boolean forward) {
            this.from = from;
            this.to = to;
            this.remaining = remaining;
            this.cost = cost;
            this.forward = forward;
        }

        long flow() {
            return reverse.remaining;
        }
    }

    record Cost(BigDecimal priorityPenalty, BigDecimal transport) implements Comparable<Cost> {
        static final Cost ZERO = new Cost(BigDecimal.ZERO, BigDecimal.ZERO);

        Cost add(Cost other) {
            if (other == ZERO) {
                return this;
            }
            if (this == ZERO) {
                return other;
            }
            return new Cost(priorityPenalty.add(other.priorityPenalty), transport.add(other.transport));
        }

        Cost subtract(Cost other) {
            if (other == ZERO) {
                return this;
            }
            return new Cost(priorityPenalty.subtract(other.priorityPenalty), transport.subtract(other.transport));
        }

        Cost negate() {
            return new Cost(priorityPenalty.negate(), transport.negate());
        }

        @Override
        public int compareTo(Cost other) {
            int priority = priorityPenalty.compareTo(other.priorityPenalty);
            return priority == 0 ? transport.compareTo(other.transport) : priority;
        }
    }
}
