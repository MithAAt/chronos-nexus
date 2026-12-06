package chronosnexus;

import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.SplittableRandom;
import java.util.TreeMap;
import java.util.function.Supplier;

import com.sun.management.ThreadMXBean;

import chronosnexus.DatasetGenerator.Size;

/** Bounded paired comparisons. Run outside the scaling experiment and CI. */
public final class AlgorithmBenchmark {
    static final long SEED = 2026;
    private static final int WARMUP = 3;
    private static final int RUNS = 9;
    private static final ThreadMXBean ALLOCATION = allocationBean();
    private static final Comparator<Node> NODE_ORDER = Comparator.comparingLong(Node::cost).thenComparingInt(Node::vertex);

    private AlgorithmBenchmark() {
    }

    public static void main(String[] args) {
        if (args.length != 1 || args[0].isBlank()) {
            throw new IllegalArgumentException("Usage: AlgorithmBenchmark REVISION");
        }
        System.out.println("family,scenario,variant,run,revision,seed,java,elapsed_ns,thread_allocated_bytes,states,work,quality,secondary");
        compareDijkstra(Size.SMALL, args[0]);
        compareDijkstra(Size.MEDIUM, args[0]);
        compare("knapsack", "20-items-budget-40", "pruned", "unpruned", args[0],
                () -> {
                    var items = new DatasetGenerator().generate(Size.SMALL, SEED, 1).scenario().investments();
                    return () -> knapsack(items, 40, true);
                },
                () -> {
                    var items = new DatasetGenerator().generate(Size.SMALL, SEED, 1).scenario().investments();
                    return () -> knapsack(items, 40, false);
                });
        compareReplanning("local", ReplanningScenarios::local, args[0]);
        compareReplanning("capacity", ReplanningScenarios::capacity, args[0]);
        compareReplanning("opportunity", ReplanningScenarios::opportunity, args[0]);
        compareReplanning("inventory", ReplanningScenarios::inventory, args[0]);
    }

    private static void compareDijkstra(Size size, String revision) {
        var graph = new DatasetGenerator().generate(size, SEED, 1).scenario().graph();
        var fixture = routingFixture(graph);
        var queries = queries(fixture.planets().size());
        compare("dijkstra", size.name(), "priority_queue", "linear_scan", revision,
                () -> () -> routeBatch(fixture.edges(), queries, true),
                () -> () -> routeBatch(fixture.edges(), queries, false));
    }

    private static void compareReplanning(String scenario, Supplier<ReplanningScenarios.Fixture> factory,
                                          String revision) {
        compare("replanning", scenario, "incremental", "full", revision,
                () -> replanningTask(factory, false), () -> replanningTask(factory, true));
    }

    private static Supplier<Work> replanningTask(Supplier<ReplanningScenarios.Fixture> factory, boolean full) {
        var fixture = factory.get();
        return () -> {
            var result = full ? fixture.replanner().replanFully(fixture.event()) : fixture.replanner().replan(fixture.event());
            var metrics = result.metrics();
            return new Work(metrics.reused(), metrics.recalculated(), Integer.toString(metrics.feasible()),
                    metrics.scheduledPriority() + "|" + metrics.operatingCost().toPlainString()
                            + "|" + metrics.uncoveredUnits() + "|" + result.mode());
        };
    }

    private static void compare(String family, String scenario, String aName, String bName, String revision,
                                Supplier<Supplier<Work>> aTask, Supplier<Supplier<Work>> bTask) {
        for (int run = -WARMUP; run < RUNS; run++) {
            Measurement a;
            Measurement b;
            if (run % 2 == 0) {
                a = measure(aTask.get());
                b = measure(bTask.get());
            } else {
                b = measure(bTask.get());
                a = measure(aTask.get());
            }
            if (run >= 0) {
                if (!family.equals("replanning") && (!a.work().quality().equals(b.work().quality())
                        || !a.work().secondary().equals(b.work().secondary()))) {
                    throw new IllegalStateException("Exact variants disagree: " + family);
                }
                report(family, scenario, aName, run + 1, revision, a);
                report(family, scenario, bName, run + 1, revision, b);
            }
        }
    }

    private static Measurement measure(Supplier<Work> task) {
        long before = allocated();
        long started = System.nanoTime();
        Work work = task.get();
        long elapsed = System.nanoTime() - started;
        long after = allocated();
        return new Measurement(elapsed, before < 0 || after < 0 ? "" : Long.toString(after - before), work);
    }

    private static void report(String family, String scenario, String variant, int run, String revision,
                               Measurement measurement) {
        Work work = measurement.work();
        System.out.printf("%s,%s,%s,%d,%s,%d,%s,%d,%s,%d,%d,%s,%s%n", family, scenario, variant, run,
                revision, SEED, System.getProperty("java.version"), measurement.elapsed(), measurement.allocated(),
                work.states(), work.work(), work.quality(), work.secondary());
    }

    private static ThreadMXBean allocationBean() {
        if (ManagementFactory.getThreadMXBean() instanceof ThreadMXBean bean && bean.isThreadAllocatedMemorySupported()) {
            bean.setThreadAllocatedMemoryEnabled(true);
            return bean;
        }
        return null;
    }

    private static long allocated() {
        return ALLOCATION == null ? -1 : ALLOCATION.getCurrentThreadAllocatedBytes();
    }

    static RoutingFixture routingFixture(GalaxyGraph graph) {
        var planets = List.copyOf(graph.getPlanets());
        var index = new java.util.HashMap<Planet, Integer>();
        for (int i = 0; i < planets.size(); i++) {
            index.put(planets.get(i), i);
        }
        var edges = new ArrayList<List<Link>>();
        for (Planet planet : planets) {
            edges.add(graph.getOutgoingIdentifiedRoutes(planet).stream().filter(edge -> edge.route().available())
                    .map(edge -> new Link(index.get(edge.route().destination()), edge.route().distance())).toList());
        }
        return new RoutingFixture(planets, edges);
    }

    static List<Query> queries(int vertices) {
        var random = new SplittableRandom(SEED);
        var queries = new ArrayList<Query>();
        for (int i = 0; i < 24; i++) {
            queries.add(new Query(random.nextInt(vertices), random.nextInt(vertices)));
        }
        return queries;
    }

    private static Work routeBatch(List<List<Link>> graph, List<Query> queries, boolean queued) {
        long sum = 0;
        long states = 0;
        long work = 0;
        int unreachable = 0;
        for (Query query : queries) {
            var result = distance(graph, query, queued);
            states += result.settled();
            work += result.inspections();
            if (result.cost() == Long.MAX_VALUE) {
                unreachable++;
            } else {
                sum += result.cost();
            }
        }
        return new Work(states, work, Long.toString(sum), Integer.toString(unreachable));
    }

    static Distance distance(List<List<Link>> graph, Query query, boolean queued) {
        int count = graph.size();
        long[] distances = new long[count];
        boolean[] settled = new boolean[count];
        Arrays.fill(distances, Long.MAX_VALUE);
        distances[query.from()] = 0;
        Frontier frontier = queued ? new HeapFrontier() : new LinearFrontier(distances, settled);
        frontier.offer(query.from(), 0);
        int visited = 0;
        for (int vertex = frontier.next(distances); vertex >= 0; vertex = frontier.next(distances)) {
            settled[vertex] = true;
            visited++;
            if (vertex == query.to()) {
                return new Distance(distances[vertex], visited, frontier.inspections());
            }
            for (Link edge : graph.get(vertex)) {
                long candidate = distances[vertex] + edge.distance();
                if (candidate < distances[edge.to()]) {
                    distances[edge.to()] = candidate;
                    frontier.offer(edge.to(), candidate);
                }
            }
        }
        return new Distance(Long.MAX_VALUE, visited, frontier.inspections());
    }

    static Work knapsack(List<InfrastructureCandidate> candidates, long budget, boolean prune) {
        TreeMap<Long, Long> current = new TreeMap<>();
        current.put(0L, 0L);
        long states = 1;
        long work = 0;
        for (var item : candidates) {
            long cost = item.constructionCost();
            if (cost > budget || item.strategicBenefit() == 0) {
                continue;
            }
            var next = new TreeMap<>(current);
            for (var entry : current.headMap(budget - cost, true).entrySet()) {
                work++;
                next.merge(entry.getKey() + cost, entry.getValue() + item.strategicBenefit(), Math::max);
            }
            if (prune) {
                long best = -1;
                Iterator<Long> values = next.values().iterator();
                while (values.hasNext()) {
                    long value = values.next();
                    if (value <= best) {
                        values.remove();
                    } else {
                        best = value;
                    }
                }
            }
            states += next.size();
            current = next;
        }

        long bestCost = 0;
        long bestBenefit = 0;
        for (Map.Entry<Long, Long> entry : current.entrySet()) {
            if (entry.getValue() > bestBenefit) {
                bestBenefit = entry.getValue();
                bestCost = entry.getKey();
            }
        }
        return new Work(states, work, Long.toString(bestBenefit), Long.toString(bestCost));
    }

    private interface Frontier {
        void offer(int vertex, long cost);

        int next(long[] distances);

        long inspections();
    }

    private static final class HeapFrontier implements Frontier {
        private long inspections;
        private final PriorityQueue<Node> queue = new PriorityQueue<>((left, right) -> {
            inspections++;
            return NODE_ORDER.compare(left, right);
        });

        @Override
        public void offer(int vertex, long cost) {
            queue.add(new Node(vertex, cost));
        }

        @Override
        public int next(long[] distances) {
            while (!queue.isEmpty()) {
                Node node = queue.remove();
                if (node.cost() == distances[node.vertex()]) {
                    return node.vertex();
                }
            }
            return -1;
        }

        @Override
        public long inspections() {
            return inspections;
        }
    }

    private static final class LinearFrontier implements Frontier {
        private final long[] distances;
        private final boolean[] settled;
        private long inspections;

        private LinearFrontier(long[] distances, boolean[] settled) {
            this.distances = distances;
            this.settled = settled;
        }

        @Override
        public void offer(int vertex, long cost) {
            // The shared distance array already stores this entry.
        }

        @Override
        public int next(long[] ignored) {
            int best = -1;
            long cost = Long.MAX_VALUE;
            for (int vertex = 0; vertex < distances.length; vertex++) {
                inspections++;
                if (!settled[vertex] && distances[vertex] < cost) {
                    cost = distances[vertex];
                    best = vertex;
                }
            }
            return best;
        }

        @Override
        public long inspections() {
            return inspections;
        }
    }

    record Work(long states, long work, String quality, String secondary) {
    }

    record Distance(long cost, int settled, long inspections) {
    }

    record Query(int from, int to) {
    }

    record RoutingFixture(List<Planet> planets, List<List<Link>> edges) {
    }

    record Link(int to, int distance) {
    }

    private record Node(int vertex, long cost) {
    }

    private record Measurement(long elapsed, String allocated, Work work) {
    }
}
