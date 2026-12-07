package chronosnexus;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

import com.sun.management.OperatingSystemMXBean;
import chronosnexus.CivilizationScore.Term;
import chronosnexus.DatasetGenerator.Size;

/** Runs a single dataset in a bounded child JVM and writes one CSV result. */
public final class DatasetBenchmark {
    private static final String HEADER = "dataset,planets,routes,missions,seed,trials,revision,java,os,arch,cpu_threads,"
            + "heap_limit_mib,timeout_seconds,available_ram_bytes,status,process_wall_ns,last_phase,hotspot,hotspot_samples,"
            + "stack_samples,generation_ns,initial_plan_ns,event_update_ns,total_ns,sampled_peak_heap_bytes,"
            + "initial_score,final_score,initial_feasible,final_feasible,initial_priority,final_priority,"
            + "initial_uncovered,final_uncovered,initial_operating_cost,final_operating_cost,recalculated,reused,"
            + "flow_relaxations,flow_augmentations,cache_hits,cache_misses,cache_peak_slots";
    private static final int WORKER_COLUMNS = 22;
    private static final long MIB = 1024L * 1024;

    private DatasetBenchmark() {
    }

    public static void main(String[] args) throws IOException, InterruptedException {
        if (args.length == 5 && args[0].equals("--worker")) {
            try {
                runWorker(Size.valueOf(args[1]), Long.parseLong(args[2]), Integer.parseInt(args[3]), args[4]);
            } catch (OutOfMemoryError error) {
                System.exit(3);
            }
            return;
        }
        if ((args.length != 5 && args.length != 6) || args[3].isBlank()) {
            throw new IllegalArgumentException("Usage: DatasetBenchmark SIZE SEED TRIALS REVISION OUTPUT.csv [cached|uncached]");
        }
        Size size = Size.valueOf(args[0]);
        long seed = Long.parseLong(args[1]);
        int trials = Integer.parseInt(args[2]);
        if (trials <= 0) {
            throw new IllegalArgumentException("Trials must be positive");
        }

        String cacheMode = args.length == 6 ? args[5] : "default";
        if (!List.of("default", "cached", "uncached").contains(cacheMode)) {
            throw new IllegalArgumentException("Invalid duration cache mode: " + cacheMode);
        }
        Path output = Path.of(args[4]);
        Files.writeString(output, HEADER + System.lineSeparator(), StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        Budget budget = Budget.forSize(size);
        long available = ManagementFactory.getOperatingSystemMXBean() instanceof OperatingSystemMXBean os
                ? os.getFreeMemorySize() : -1;
        Outcome outcome;
        try {
            outcome = available < (budget.heapMiB() + 512L) * MIB
                    ? Outcome.empty("SKIPPED_SAFETY") : runChild(size, seed, trials, budget, cacheMode);
        } catch (IOException error) {
            System.err.println(error.getMessage());
            outcome = Outcome.empty("ERROR");
        }
        String row = csv(size, size.planets(), size.routes(), size.missions(), seed, trials, args[3],
                System.getProperty("java.version"), System.getProperty("os.name"), System.getProperty("os.arch"),
                Runtime.getRuntime().availableProcessors(), budget.heapMiB(), budget.timeoutSeconds(),
                available < 0 ? "" : available, outcome.status(), outcome.wall(), outcome.phase(), outcome.hotspot(),
                outcome.hotspotSamples(), outcome.stackSamples()) + "," + outcome.measurements();
        Files.writeString(output, row + System.lineSeparator(), StandardOpenOption.APPEND);
        System.out.println(row);
        if (!outcome.status().equals("OK")) {
            System.exit(2);
        }
    }

    private static Outcome runChild(Size size, long seed, int trials, Budget budget, String cacheMode)
            throws IOException, InterruptedException {
        Path log = Files.createTempFile("chronos-benchmark-", ".log");
        String java = Path.of(System.getProperty("java.home"), "bin",
                System.getProperty("os.name").startsWith("Windows") ? "java.exe" : "java").toString();
        List<String> command = List.of(java, "-Xmx" + budget.heapMiB() + "m", "-XX:MaxMetaspaceSize=128m",
                "-XX:MaxDirectMemorySize=64m", "-Xss512k", "-XX:+UseSerialGC", "-XX:ActiveProcessorCount=2",
                "-cp", System.getProperty("java.class.path"), DatasetBenchmark.class.getName(),
                "--worker", size.name(), Long.toString(seed), Integer.toString(trials), cacheMode);
        Process child = null;
        try {
            long started = System.nanoTime();
            child = new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(log.toFile()).start();
            boolean finished = child.waitFor(budget.timeoutSeconds(), TimeUnit.SECONDS);
            if (!finished) {
                terminate(child);
            }
            long wall = System.nanoTime() - started;
            String status = !finished ? "TIMEOUT" : switch (child.exitValue()) {
                case 0 -> "OK";
                case 3 -> "OOM";
                default -> "ERROR";
            };
            return collect(status, wall, Files.readAllLines(log));
        } finally {
            if (child != null && child.isAlive()) {
                terminate(child);
            }
            Files.deleteIfExists(log);
        }
    }

    private static void terminate(Process child) throws InterruptedException, IOException {
        child.destroyForcibly();
        if (!child.waitFor(5, TimeUnit.SECONDS)) {
            throw new IOException("Benchmark child did not exit after forced termination");
        }
    }

    private static Outcome collect(String status, long wall, List<String> lines) {
        String[] partial = new String[16];
        Arrays.fill(partial, "");
        String finished = "";
        Map<String, Integer> stackCounts = new HashMap<>();
        int samples = 0;
        for (String line : lines) {
            if (line.startsWith("progress,")) {
                String[] fields = line.split(",", -1);
                if (fields.length == partial.length) {
                    partial = fields;
                    if (!fields[5].isEmpty()) {
                        stackCounts.merge(fields[5], 1, Integer::sum);
                        samples++;
                    }
                }
            } else if (line.startsWith("result,")) {
                String result = line.substring("result,".length());
                if (result.split(",", -1).length == WORKER_COLUMNS) {
                    finished = result;
                }
            } else if (!line.isBlank()) {
                System.err.println(line);
            }
        }
        if (status.equals("OK") && finished.isEmpty()) {
            status = "ERROR";
        }
        var hotspot = stackCounts.entrySet().stream()
                .max(Comparator.comparingInt(Map.Entry<String, Integer>::getValue).thenComparing(Map.Entry::getKey));
        String measurements = status.equals("OK") ? finished
                : csv(partial[2], partial[3], "", "", partial[4], partial[11], "", partial[12], "",
                        partial[13], "", partial[14], "", partial[15], "", "", "",
                        partial[6], partial[7], partial[8], partial[9], partial[10]);
        return new Outcome(status, Long.toString(wall), status.equals("OK") ? "COMPLETE" : partial[1],
                hotspot.map(Map.Entry::getKey).orElse(""), hotspot.map(Map.Entry::getValue).orElse(0), samples,
                measurements);
    }

    private static void runWorker(Size size, long seed, int trials, String cacheMode) throws InterruptedException {
        var work = new MinimumCostFlow.Work();
        MinimumCostFlow.measureWork(work);
        var cache = cacheMode.equals("default") ? null : new MissionScheduler.CacheWork(cacheMode.equals("cached"));
        if (cache != null) {
            MissionScheduler.measureCache(cache);
        }
        var monitor = new Monitor(Thread.currentThread(), work, cache);
        var sampler = Thread.ofVirtual().start(monitor::sampleUntilInterrupted);
        long started = System.nanoTime();
        var dataset = new DatasetGenerator().generate(size, seed, trials);
        long generated = System.nanoTime();
        monitor.phase(new Progress("INITIAL_PLAN", Long.toString(generated - started), "", null));
        var session = new CivilizationOptimizer().optimize(dataset.scenario());
        var initial = session.current();
        long planned = System.nanoTime();
        monitor.phase(new Progress("EVENTS", Long.toString(generated - started), Long.toString(planned - generated),
                new InitialQuality(initial.score(), initial.feasibleMissions(), initial.coveredPriority(),
                        initial.uncoveredShortage(), initial.scoreMetrics().getOrDefault(Term.TRANSPORTATION_COST,
                                java.math.BigDecimal.ZERO))));
        long recalculated = 0;
        long reused = 0;
        for (Event event : dataset.events()) {
            var update = session.apply(event);
            recalculated += update.repair().metrics().recalculated();
            reused += update.repair().metrics().reused();
            monitor.sample();
        }
        long updated = System.nanoTime();
        var result = session.current();
        sampler.interrupt();
        sampler.join();
        MinimumCostFlow.stopMeasuringWork();
        MissionScheduler.stopMeasuringCache();
        System.out.println("result," + csv(generated - started, planned - generated, updated - planned,
                updated - started, monitor.maximum.get(), initial.score().toPlainString(),
                result.score().toPlainString(), initial.feasibleMissions(), result.feasibleMissions(),
                initial.coveredPriority(), result.coveredPriority(), initial.uncoveredShortage(), result.uncoveredShortage(),
                initial.scoreMetrics().getOrDefault(Term.TRANSPORTATION_COST, java.math.BigDecimal.ZERO),
                result.scoreMetrics().getOrDefault(Term.TRANSPORTATION_COST, java.math.BigDecimal.ZERO),
                recalculated, reused, work.relaxations, work.augmentations) + "," + cacheMetrics(cache));
    }

    private static String csv(Object... values) {
        return Arrays.stream(values).map(Object::toString).map(DatasetBenchmark::escape)
                .collect(Collectors.joining(","));
    }

    private static String escape(String value) {
        if (value.indexOf(',') >= 0 || value.indexOf('"') >= 0 || value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0) {
            return '"' + value.replace("\"", "\"\"") + '"';
        }
        return value;
    }

    private static String cacheMetrics(MissionScheduler.CacheWork cache) {
        return cache == null ? ",," : csv(cache.hits, cache.misses, cache.peakSlots);
    }

    private record InitialQuality(java.math.BigDecimal score, int feasible, long priority,
                                  java.math.BigInteger uncovered, java.math.BigDecimal cost) {
        String csvFields() {
            return csv(score, feasible, priority, uncovered, cost);
        }
    }

    private record Progress(String phase, String generation, String initialPlan, InitialQuality quality) {
    }

    private static final class Monitor {
        private final AtomicLong maximum = new AtomicLong();
        private final Thread worker;
        private final MinimumCostFlow.Work work;
        private final MissionScheduler.CacheWork cache;
        private Progress progress = new Progress("GENERATION", "", "", null);

        private Monitor(Thread worker, MinimumCostFlow.Work work, MissionScheduler.CacheWork cache) {
            this.worker = worker;
            this.work = work;
            this.cache = cache;
        }

        void sample() {
            maximum.accumulateAndGet(ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed(), Math::max);
        }

        synchronized void phase(Progress next) {
            progress = next;
            sample();
            writeCheckpoint("");
        }

        private synchronized void writeCheckpoint(String stack) {
            var current = progress;
            System.out.println(csv("progress", current.phase(), current.generation(), current.initialPlan(),
                    maximum.get(), stack, work.relaxations, work.augmentations) + "," + cacheMetrics(cache)
                    + "," + (current.quality() == null ? ",,,," : current.quality().csvFields()));
        }

        void sampleUntilInterrupted() {
            try {
                int ticks = 0;
                while (!Thread.currentThread().isInterrupted()) {
                    sample();
                    if (ticks++ % 100 == 0) {
                        String stack = Arrays.stream(worker.getStackTrace())
                                .filter(frame -> frame.getClassName().startsWith("chronosnexus."))
                                .filter(frame -> !frame.getClassName().startsWith(DatasetBenchmark.class.getName()))
                                .map(frame -> frame.getClassName() + "." + frame.getMethodName())
                                .findFirst().orElse("");
                        writeCheckpoint(stack);
                    }
                    Thread.sleep(10);
                }
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        }
    }

    record Budget(int heapMiB, int timeoutSeconds) {
        static Budget forSize(Size size) {
            return switch (size) {
                case SMALL -> new Budget(512, 60);
                case MEDIUM -> new Budget(768, 120);
                case LARGE -> new Budget(1024, 180);
                case EXTREME -> new Budget(2048, 240);
            };
        }
    }

    private record Outcome(String status, String wall, String phase, String hotspot, int hotspotSamples, int stackSamples,
                           String measurements) {
        static Outcome empty(String status) {
            return new Outcome(status, "", "", "", 0, 0, ",".repeat(WORKER_COLUMNS - 1));
        }
    }
}
