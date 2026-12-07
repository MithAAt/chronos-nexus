"""Summarize observed metrics without filling in missing values."""
import argparse
import csv
from collections import defaultdict
from decimal import Decimal
from pathlib import Path
from statistics import median


SCALING_METRICS = (
    "process_wall_ns", "generation_ns", "initial_plan_ns", "event_update_ns", "total_ns",
    "sampled_peak_heap_bytes", "initial_score", "final_score", "initial_feasible",
    "final_feasible", "initial_priority", "final_priority", "initial_uncovered",
    "final_uncovered", "initial_operating_cost", "final_operating_cost", "recalculated", "reused",
)
COMPARISON_METRICS = ("elapsed_ns", "thread_allocated_bytes", "states", "work")


def summarize(source, destination, group_columns, metrics, optional_metrics=()):
    groups = defaultdict(list)
    with source.open(encoding="utf-8-sig", newline="") as file:
        reader = csv.DictReader(file)
        metrics += tuple(metric for metric in optional_metrics if metric in (reader.fieldnames or ()))
        for row in reader:
            if row["run"] != "warmup":
                groups[tuple(row[column] for column in group_columns)].append(row)

    with destination.open("x", encoding="utf-8", newline="") as file:
        writer = csv.writer(file, lineterminator="\n")
        writer.writerow([*group_columns, "metric", "observed", "measured_runs", "median", "min", "max"])
        for key, rows in groups.items():
            for metric in metrics:
                values = [Decimal(row[metric]) for row in rows if row[metric]]
                summary = [median(values), min(values), max(values)] if values else ["", "", ""]
                writer.writerow([*key, metric, len(values), len(rows), *summary])


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("experiment", choices=("scaling", "comparison", "scheduler"))
    parser.add_argument("source", type=Path)
    parser.add_argument("destination", type=Path)
    args = parser.parse_args()
    if args.experiment == "scheduler":
        summarize(args.source, args.destination, ("dataset", "mode", "status"), SCALING_METRICS,
                  ("cache_hits", "cache_misses", "cache_peak_slots"))
    elif args.experiment == "scaling":
        summarize(args.source, args.destination, ("dataset", "status"), SCALING_METRICS,
                  ("flow_relaxations", "flow_augmentations"))
    else:
        summarize(args.source, args.destination, ("family", "scenario", "variant"), COMPARISON_METRICS)


if __name__ == "__main__":
    main()
