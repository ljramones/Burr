"""Read-only preflight and table regeneration for Burr's private M4 evidence."""

import argparse
import csv
import hashlib
import json
import math
import sys
from pathlib import Path
from statistics import median


def require(condition, message):
    if not condition:
        raise ValueError(message)


class Archive:
    """Resolve evidence by its frozen SHA-256, including files kept outside the checkout."""

    def __init__(self, index):
        self.index = json.loads(index.read_bytes())
        self.paths = {}
        for name, digest in self.index["files"].items():
            path = index.parent / name
            with path.open("rb") as source:
                actual = hashlib.file_digest(source, "sha256").hexdigest()
            require(actual == digest, f"Changed file: {name}")
            self.paths[digest] = path
        self.processes = set()
        self.idle_reports = set()
        self.pilots = {}

    def read(self, digest):
        data = self.paths[digest].read_bytes()
        require(hashlib.sha256(data).hexdigest() == digest, "Evidence changed during replay")
        return json.loads(data)

    def verify_links(self, record, fields):
        for field in fields:
            require(record[field + "_sha256"] in self.paths, f"Missing evidence: {field}")


def positive_integer(value):
    return type(value) is int and value > 0


def check_schedule(plan):
    schedule = plan["run_order"]
    require(isinstance(schedule, list) and len(schedule) == plan["planned_blocks"] >= 2,
            "Invalid planned block count")
    require(set(schedule) <= {"ABBA", "BAAB"}, "Unexpected block order")
    if schedule.count("ABBA") != schedule.count("BAAB"):
        require(plan.get("protocol_order_rule"), "Unbalanced schedule without a host rule")
    require(positive_integer(plan["ops"]), "Invalid operations per interval")
    require(type(plan["max_retries"]) is int and plan["max_retries"] >= 0, "Invalid retry limit")
    require(isinstance(plan["exclusions"], list) and all(plan["exclusions"]), "Invalid exclusions")


def summarize(archive, cell, plan, chronology):
    """Reconstruct Score.java's per-block estimates from the original attempts."""
    check_schedule(plan)
    schedule = plan["run_order"]
    records = {arm["arm"]: arm["record_sha256"] for arm in plan["arms"]}
    thresholds = archive.read(plan["idle_thresholds_sha256"])
    require(thresholds["protocol"] == "v2" and thresholds["registered"], "Unregistered CPU limits")
    savings, ratios, pairs = [], [], {}
    rejected = 0
    for attempt in archive.read(chronology):
        require(attempt["cell_sha256"] == cell, "Mixed comparison manifests")
        require(attempt["window_id"] == plan["window_id"] and attempt["phase"] == plan["phase"],
                "Mixed windows or phases")
        require(len(savings) < len(schedule), "Extra attempt after stopping point")
        order = schedule[len(savings)]
        require(attempt["order"] == order, "Unexpected order or replacement")
        processes = attempt["process_ids"]
        require(isinstance(processes, list), "Missing process list")
        for process in processes:
            require(isinstance(process, str) and process and process not in archive.processes,
                    "Missing or reused process instance")
            archive.processes.add(process)
        if attempt["rejection"] is not None:
            require(attempt["rejection"] in plan["exclusions"], "Undeclared exclusion")
            rejected += 1
            require(rejected <= plan["max_retries"], "Retry budget exceeded")
            continue
        require(len(processes) == len(attempt["idle_sha256"]) == 4, "Incomplete process evidence")
        require(attempt["loaded_records"] == [records[arm] for arm in order], "Changed loaded record")
        for digest in attempt["idle_sha256"]:
            require(digest not in archive.idle_reports, "Reused idle check")
            archive.idle_reports.add(digest)
            idle = archive.read(digest)
            require(idle["protocol"] == "v2" and idle["pass"] is True, "Failed CPU idle check")
            require(idle["samples"] == thresholds["sample_s"] and idle["tries"], "Missing idle samples")
            for key in ("registered", "per_process_limit_pct", "load1_limit", "allowlist",
                        "resample_interval_s", "max_wait_s"):
                require(idle["thresholds"][key] == thresholds[key], "Changed CPU idle limits")
        require(attempt["output_verified"] is True, "Unverified timed output")
        durations = attempt["ns"]
        require(len(durations) == 4 and all(map(positive_integer, durations)), "Invalid interval totals")
        require(attempt["ops"] == plan["ops"], "Changed batch length")
        divisor = 2 * plan["ops"]
        outside = (durations[0] + durations[3]) / divisor
        inside = (durations[1] + durations[2]) / divisor
        a, b = (outside, inside) if order == "ABBA" else (inside, outside)
        saving = (a - b) / 1000
        savings.append(saving)
        ratios.append(a / b)
        pair = attempt["pair_id"]
        require(isinstance(pair, str) and pair, "Missing pair identity")
        pairs.setdefault(pair, []).append(saving)
    require(len(savings) == len(schedule), "Incomplete comparison")
    return {
        "valid": len(savings), "rejected": rejected, "pairs": len(pairs),
        "ratio": median(ratios), "saved_us": median(savings),
        "absolute_us": median(map(abs, savings)), "min_us": min(savings), "max_us": max(savings),
        "pair_savings": sorted(median(values) for values in pairs.values()),
    }


def verify_arms(archive, plan):
    a, b = plan["arms"]
    for expected, arm in zip("AB", (a, b)):
        require(arm["arm"] == expected, "Wrong arm order")
        record = archive.read(arm["record_sha256"])
        require(record["candidate_id"] == arm["candidate_id"], "Candidate record mismatch")
        archive.verify_links(arm, ["options_and_control_policy"])
        for key in ("cache_state", "timed_operation", "output_ownership", "total_cpu_budget"):
            require(arm[key], f"Missing arm setting: {key}")
        artifacts = record["software"]["artifacts"]
        require(artifacts and all(item["sha256"] in archive.paths for item in artifacts),
                "Missing candidate artifact")
    return a["candidate_id"], b["candidate_id"]


def check_confirmation(archive, plan):
    screen_id = plan["screen_sha256"]
    screen = archive.read(screen_id)
    require(screen["phase"] == "screen" and screen["window_id"] != plan["window_id"],
            "Confirmation requires a fresh window")
    for field in ("study", "workload", "workload_manifest_sha256", "arms", "primary_metric",
                  "common_profile_id", "case_policies_sha256", "case_input_hashes_sha256",
                  "authorized_spans_sha256", "harness_sha256", "protocol_sha256", "scorer_sha256"):
        require(screen[field] == plan[field], f"Confirmation changed {field}")
    require(screen_id in archive.index["plans"] and screen_id in archive.index["results"],
            "Include the original screen and its evidence")
    require(plan["primary_claim"], "Missing preselected claim")
    if plan["uncertainty"] == "median-12":
        require(plan["planned_blocks"] >= 12 and plan["primary_metric"] == "saved_us"
                and plan["study"] in ("E0", "E1", "E2"),
                "Median interval requires 12 independent latency pairs")


def qualify(archive, plan):
    """Check the pilot and its reviews before admitting a screen or confirmation plan."""
    require(plan["phase"] in ("screen", "confirmation"), "Pilot data cannot be scored")
    require(plan["study"] in ("E0", "E1", "E2", "E3"), "Expected an exact-ID study")
    require(plan["protocol_revision"] == "v2" and plan["window_id"], "Missing v2 window")
    check_schedule(plan)
    for field in ("workload", "study", "primary_metric", "common_profile_id", "uncertainty",
                  "warmup", "stability", "stop_rule", "expected_benefit", "noise_measure"):
        require(plan[field], f"Missing frozen setting: {field}")
    require(type(plan["seed"]) is int, "Missing recorded seed")
    for key in ("min_saved_us", "max_p95_us", "max_peak_rss_bytes"):
        value = plan[key]
        require(value is None or (type(value) in (float, int) and math.isfinite(value) and value >= 0),
                f"Invalid limit: {key}")
    if plan["phase"] == "confirmation":
        check_confirmation(archive, plan)
    bindings = ["host_manifest", "lockdown", "protocol", "idle_thresholds", "harness", "scorer",
                "workload_manifest", "case_input_hashes", "case_policies", "authorized_spans"]
    archive.verify_links(plan, bindings)
    verify_arms(archive, plan)
    pilot = archive.read(plan["pilot_sha256"])
    aa_cell = pilot["aa_manifest_sha256"]
    aa = archive.read(aa_cell)
    require(aa["phase"] == "pilot" and aa["window_id"] == plan["window_id"], "Stale A/A pilot")
    for key in [name + "_sha256" for name in bindings] + [
        "common_profile_id", "ops", "warmup", "protocol_revision", "workload", "study",
    ]:
        require(aa[key] == plan[key], f"Pilot binding changed: {key}")
    require(verify_arms(archive, aa) == ("burr-full", "burr-full"), "Expected full Burr A/A")
    left, right = aa["arms"]
    require({**left, "arm": "B"} == right, "A/A build or settings differ")
    require(pilot["arms"] == plan["arms"], "Pilot covers different candidates or options")
    for arm in plan["arms"]:
        if arm["candidate_id"] == "burr-full":
            require(arm["record_sha256"] == left["record_sha256"], "Different Burr build in pilot")
    for name in ("native_ledgers", "parity", "negative_controls", "timer", "stability",
                 "aa_review", "wall_time_report"):
        receipt = archive.read(pilot[name + "_sha256"])
        require(receipt["check"] == name and receipt["passed"] is True
                and receipt["window_id"] == plan["window_id"] and receipt["aa_manifest_sha256"] == aa_cell,
                f"Missing or failed pilot check: {name}")
        archive.verify_links(receipt, ["evidence"])
        if name == "aa_review":
            require(receipt["chronology_sha256"] == pilot["aa_chronology_sha256"],
                    "A/A review covers different samples")
        if name == "parity":
            count = receipt["expected_cases"]
            require(receipt["arms"] == plan["arms"] and positive_integer(count)
                    and count == receipt["before"] == receipt["after"],
                    "Incomplete parity coverage")
    key = (aa_cell, pilot["aa_chronology_sha256"])
    if key not in archive.pilots:
        archive.pilots[key] = summarize(archive, aa_cell, aa, pilot["aa_chronology_sha256"])
    return archive.pilots[key], count


def latency(samples):
    require(samples and all(map(positive_integer, samples)), "Invalid individual operation latencies")
    ordered = sorted(samples)
    return median(ordered) / 1000, ordered[math.ceil(0.95 * len(ordered)) - 1] / 1000


def report(archive, cell, plan, aa, count):
    result = archive.read(archive.index["results"][cell])
    require(result["cell_sha256"] == cell, "Wrong result index entry")
    stats = summarize(archive, cell, plan, result["chronology_sha256"])
    savings = stats.pop("pair_savings")
    a, b = plan["arms"]
    row = dict(window=plan["window_id"], phase=plan["phase"], cell_sha256=cell,
               study=plan["study"], workload=plan["workload"], cache=b["cache_state"],
               candidate=b["candidate_id"], reference=a["candidate_id"], parity_cases=count,
               **stats, aa_signed_us=aa["saved_us"], aa_absolute_us=aa["absolute_us"],
               aa_min_us=aa["min_us"], aa_max_us=aa["max_us"])
    for arm in "AB":
        measurements = archive.read(result[arm + "_metrics_sha256"])
        require(measurements["cell_sha256"] == cell and measurements["arm"] == arm,
                "Mismatched operation samples")
        samples = measurements["operation_ns"]
        if samples is not None:
            require(measurements["pass_id"], "Missing individual latency pass identity")
        middle, tail = latency(samples) if samples is not None else (None, None)
        row[arm + "_median_us"] = middle
        row[arm + "_p95_us"] = tail
        memory = measurements["peak_rss_bytes"]
        require(memory is None or positive_integer(memory), "Invalid peak RSS")
        row[arm + "_peak_rss_bytes"] = memory
    row.update(lower_us=None, upper_us=None, independent_pairs=None, recommendation="defer",
               reason="exploratory" if plan["phase"] == "screen" else "descriptive only")
    if result["independence_verified"] is True:
        review = archive.read(result["independence_review_sha256"])
        require(review["cell_sha256"] == cell and review["passed"] is True
                and review["chronology_sha256"] == result["chronology_sha256"],
                "Missing independent observation review")
        row["independent_pairs"] = len(savings)
        if plan["phase"] == "confirmation" and plan["uncertainty"] == "median-12":
            require(len(savings) == 12, "Expected 12 independent pairs")
            row.update(lower_us=savings[2], upper_us=savings[9])
            limits = (plan["min_saved_us"], plan["max_p95_us"], plan["max_peak_rss_bytes"])
            if None in limits or None in (row["B_p95_us"], row["B_peak_rss_bytes"]):
                row["reason"] = "limits or measurements missing"
            elif plan["noise_measure"] != "median_absolute_us":
                row["reason"] = "review alternative noise measure"
            elif (savings[2] <= max(plan["min_saved_us"], aa["absolute_us"])
                  or row["B_p95_us"] > plan["max_p95_us"]
                  or row["B_peak_rss_bytes"] > plan["max_peak_rss_bytes"]):
                row["reason"] = "benefit, noise or cost limit"
            else:
                row["reason"] = "review replication, drift and order before decision"
    return row


def replay(index, action, output):
    archive = Archive(index)
    plans = archive.index["plans"]
    require(plans and len(set(plans)) == len(plans), "Empty or repeated plan")
    rows = []
    for cell in plans:
        plan = archive.read(cell)
        aa, count = qualify(archive, plan)
        if action == "report" or cell in archive.index["results"]:
            rows.append(report(archive, cell, plan, aa, count))
    if action == "check":
        print(f"Verified pilot evidence for {len(plans)} plans. Host authorization is separate.", file=output)
    else:
        writer = csv.DictWriter(output, fieldnames=rows[0], delimiter="\t", lineterminator="\n")
        writer.writeheader()
        writer.writerows(rows)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("action", choices=["check", "report"])
    parser.add_argument("index", type=Path)
    args = parser.parse_args()
    try:
        replay(args.index, args.action, sys.stdout)
    except (ValueError, KeyError, OSError, TypeError, OverflowError) as error:
        sys.exit(f"Evidence check failed: {error}")
