package chronosnexus;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Successive shortest augmenting paths over a residual network. */
final class MinimumCostFlow {
    private final List<List<Arc>> outgoing = new ArrayList<>();
    private final List<Arc> residualArcs = new ArrayList<>();

    MinimumCostFlow(int vertexCount) {
        for (int i = 0; i < vertexCount; i++) {
            outgoing.add(new ArrayList<>());
        }
    }

    Arc addArc(int from, int to, long capacity, Cost cost) {
        Arc forward = new Arc(from, to, capacity, cost);
        Arc reverse = new Arc(to, from, 0, cost.negate());
        forward.reverse = reverse;
        reverse.reverse = forward;
        outgoing.get(from).add(forward);
        residualArcs.add(forward);
        residualArcs.add(reverse);
        return forward;
    }

    void solve(int source, int sink) {
        List<Arc> path = shortestResidualPath(source, sink);
        while (!path.isEmpty()) {
            long amount = path.stream().mapToLong(arc -> arc.remaining).min().orElseThrow();
            for (Arc arc : path) {
                arc.remaining -= amount;
                arc.reverse.remaining += amount;
            }
            path = shortestResidualPath(source, sink);
        }
    }

    List<Arc> findFlowPath(int source, int sink) {
        Arc[] previous = new Arc[outgoing.size()];
        boolean[] visited = new boolean[outgoing.size()];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        queue.add(source);
        visited[source] = true;
        while (!queue.isEmpty() && !visited[sink]) {
            for (Arc arc : outgoing.get(queue.remove())) {
                if (!visited[arc.to] && arc.flow() > 0) {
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

    private List<Arc> shortestResidualPath(int source, int sink) {
        Cost[] distance = new Cost[outgoing.size()];
        Arc[] previous = new Arc[outgoing.size()];
        distance[source] = Cost.ZERO;
        for (int pass = 1; pass < outgoing.size(); pass++) {
            boolean changed = false;
            for (Arc arc : residualArcs) {
                if (arc.remaining == 0 || distance[arc.from] == null) {
                    continue;
                }
                Cost candidate = distance[arc.from].add(arc.cost);
                if (distance[arc.to] == null || candidate.compareTo(distance[arc.to]) < 0) {
                    distance[arc.to] = candidate;
                    previous[arc.to] = arc;
                    changed = true;
                }
            }
            if (!changed) {
                break;
            }
        }
        return path(source, sink, previous);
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
        private Arc reverse;
        private long remaining;

        private Arc(int from, int to, long remaining, Cost cost) {
            this.from = from;
            this.to = to;
            this.remaining = remaining;
            this.cost = cost;
        }

        long flow() {
            return reverse.remaining;
        }
    }

    record Cost(BigDecimal priorityPenalty, BigDecimal transport) implements Comparable<Cost> {
        static final Cost ZERO = new Cost(BigDecimal.ZERO, BigDecimal.ZERO);

        Cost add(Cost other) {
            return new Cost(priorityPenalty.add(other.priorityPenalty), transport.add(other.transport));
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
