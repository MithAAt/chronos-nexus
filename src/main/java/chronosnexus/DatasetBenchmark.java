package chronosnexus;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

import com.sun.management.OperatingSystemMXBean;
import chronosnexus.DatasetGenerator.Size;

/** Runs a single dataset in a bounded child JVM and writes one CSV result. */
public final class DatasetBenchmark {
    private static final String HEADER = "dataset,planets,routes,missions,seed,trials,revision,java,os,arch,cpu_threads,"
            + "heap_limit_mib,timeout_seconds,status,generation_ns,initial_plan_ns,event_update_ns,sampled_peak_heap_bytes,"
            + "initial_score,final_score,initial_feasible,final_feasible,initial_uncovered,final_uncovered,recalculated,reused";
    private static final int WORKER_COLUMNS = 12;
    private static final long MIB = 1024L * 1024;

    private DatasetBenchmark() {
    }

    public static void main(String[] args) throws IOException, InterruptedException {
        if (args.length == 4 && args[0].equals("--worker")) {
            try {
                runWorker(Size.valueOf(args[1]), Long.parseLong(args[2]), Integer.parseInt(args[3]));
            } catch (OutOfMemoryError error) {
                System.exit(3);
            }
            return;
        }
        if (args.length != 5 || args[3].isBlank()) {
            throw new IllegalArgumentException("Usage: DatasetBenchmark SIZE SEED TRIALS REVISION OUTPUT.csv");
        }
        Size size = Size.valueOf(args[0]);
        long seed = Long.parseLong(args[1]);
        int trials = Integer.parseInt(args[2]);
        if (trials <= 0) {
            throw new IllegalArgumentException("Trials must be positive");
        }

        Path output = Path.of(args[4]);
        Files.writeString(output, HEADER + System.lineSeparator(), StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        Budget budget = Budget.forSize(size);
        Outcome outcome = runChild(size, seed, trials, budget);
        String row = csv(size, size.planets(), size.routes(), size.missions(), seed, trials, args[3],
                System.getProperty("java.version"), System.getProperty("os.name"), System.getProperty("os.arch"),
                Runtime.getRuntime().availableProcessors(), budget.heapMiB(), budget.timeoutSeconds(), outcome.status())
                + "," + outcome.measurements();
        Files.writeString(output, row + System.lineSeparator(), StandardOpenOption.APPEND);
        System.out.println(row);
        if (!outcome.status().equals("OK")) {
            System.exit(2);
        }
    }

    private static Outcome runChild(Size size, long seed, int trials, Budget budget)
            throws IOException, InterruptedException {
        if (ManagementFactory.getOperatingSystemMXBean() instanceof OperatingSystemMXBean os
                && os.getFreeMemorySize() < (budget.heapMiB() + 512L) * MIB) {
            return Outcome.failure("INSUFFICIENT_AVAILABLE_MEMORY");
        }
        Path log = Files.createTempFile("chronos-benchmark-", ".log");
        String java = Path.of(System.getProperty("java.home"), "bin",
                System.getProperty("os.name").startsWith("Windows") ? "java.exe" : "java").toString();
        List<String> command = List.of(java, "-Xmx" + budget.heapMiB() + "m", "-XX:MaxMetaspaceSize=128m",
                "-XX:MaxDirectMemorySize=64m", "-Xss512k", "-XX:+UseSerialGC", "-XX:ActiveProcessorCount=2",
                "-cp", System.getProperty("java.class.path"), DatasetBenchmark.class.getName(),
                "--worker", size.name(), Long.toString(seed), Integer.toString(trials));
        Process child = null;
        try {
            child = new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(log.toFile()).start();
            if (!child.waitFor(budget.timeoutSeconds(), TimeUnit.SECONDS)) {
                return Outcome.failure("TIMEOUT");
            }
            if (child.exitValue() == 3) {
                return Outcome.failure("OUT_OF_MEMORY");
            }
            String measures = Files.readString(log).strip();
            if (child.exitValue() != 0 || measures.lines().count() != 1
                    || measures.split(",", -1).length != WORKER_COLUMNS) {
                System.err.println(measures);
                return Outcome.failure("FAILED");
            }
            return new Outcome("OK", measures);
        } finally {
            if (child != null && child.isAlive()) {
                child.destroyForcibly();
                if (!child.waitFor(5, TimeUnit.SECONDS)) {
                    throw new IOException("Benchmark child did not exit after forced termination");
                }
            }
            Files.deleteIfExists(log);
        }
    }

    private static void runWorker(Size size, long seed, int trials) {
        var peak = new HeapSampler();
        var sampler = Thread.ofVirtual().start(peak::sampleUntilInterrupted);
        long started = System.nanoTime();
        var dataset = new DatasetGenerator().generate(size, seed, trials);
        long generated = System.nanoTime();
        peak.sample();
        var session = new CivilizationOptimizer().optimize(dataset.scenario());
        var initial = session.current();
        long planned = System.nanoTime();
        peak.sample();
        long recalculated = 0;
        long reused = 0;
        for (Event event : dataset.events()) {
            var update = session.apply(event);
            recalculated += update.repair().metrics().recalculated();
            reused += update.repair().metrics().reused();
            peak.sample();
        }
        long updated = System.nanoTime();
        var result = session.current();
        sampler.interrupt();
        System.out.println(csv(generated - started, planned - generated, updated - planned, peak.maximum.get(),
                initial.score().toPlainString(), result.score().toPlainString(), initial.feasibleMissions(),
                result.feasibleMissions(), initial.uncoveredShortage(), result.uncoveredShortage(), recalculated, reused));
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

    private static final class HeapSampler {
        private final AtomicLong maximum = new AtomicLong();

        void sample() {
            maximum.accumulateAndGet(ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed(), Math::max);
        }

        void sampleUntilInterrupted() {
            try {
                while (!Thread.currentThread().isInterrupted()) {
                    sample();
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

    private record Outcome(String status, String measurements) {
        static Outcome failure(String status) {
            return new Outcome(status, ",".repeat(WORKER_COLUMNS - 1));
        }
    }
}
