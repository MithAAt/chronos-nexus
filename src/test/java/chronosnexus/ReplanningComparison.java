package chronosnexus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

import chronosnexus.IncrementalReplanner.Result;

/** Small deterministic scenarios. Timing is informational and is not a test assertion. */
public final class ReplanningComparison {
    private static final int WARMUP_PAIRS = 30;
    private static final int MEASURED_PAIRS = 101;

    private ReplanningComparison() {
    }

    public static void main(String[] args) {
        System.out.println("scenario,mode,recalculated,reused,feasible,priority,operating_cost,uncovered_units,median_ns");
        compare("local", ReplanningScenarios::local);
        compare("capacity", ReplanningScenarios::capacity);
        compare("opportunity", ReplanningScenarios::opportunity);
        compare("inventory", ReplanningScenarios::inventory);
    }

    private static void compare(String name, Supplier<ReplanningScenarios.Fixture> factory) {
        List<Long> incrementalTimes = new ArrayList<>();
        List<Long> fullTimes = new ArrayList<>();
        Result incremental = null;
        Result full = null;
        for (int i = -WARMUP_PAIRS; i < MEASURED_PAIRS; i++) {
            if (i % 2 == 0) {
                incremental = run(factory, false);
                full = run(factory, true);
            } else {
                full = run(factory, true);
                incremental = run(factory, false);
            }
            if (i >= 0) {
                incrementalTimes.add(incremental.metrics().elapsedNanos());
                fullTimes.add(full.metrics().elapsedNanos());
            }
        }
        report(name, incremental, incrementalTimes);
        report(name, full, fullTimes);
    }

    private static Result run(Supplier<ReplanningScenarios.Fixture> factory, boolean full) {
        var fixture = factory.get();
        return full ? fixture.replanner().replanFully(fixture.event()) : fixture.replanner().replan(fixture.event());
    }

    private static void report(String scenario, Result result, List<Long> times) {
        Collections.sort(times);
        var metrics = result.metrics();
        System.out.printf("%s,%s,%d,%d,%d,%d,%s,%s,%d%n", scenario, result.mode(),
                metrics.recalculated(), metrics.reused(), metrics.feasible(), metrics.scheduledPriority(),
                metrics.operatingCost().toPlainString(), metrics.uncoveredUnits(), times.get(times.size() / 2));
    }
}
