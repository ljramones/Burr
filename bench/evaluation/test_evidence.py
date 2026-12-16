"""Disposable arithmetic examples for the offline report. No timings or tokenizers."""

import csv
import hashlib
import io
import json
import tempfile
import unittest
from pathlib import Path

import evidence


class EvidenceTest(unittest.TestCase):
    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)
        self.index = {"files": {}, "plans": [], "results": {}}
        self.blob = self.save({"synthetic": True})
        self.limits = dict(registered="example", per_process_limit_pct=20, load1_limit=3,
                           allowlist=[], resample_interval_s=10, max_wait_s=180)
        self.burr = self.arm("A", "burr-full")
        self.candidate = self.arm("B", "example")

    def save(self, obj):
        data = json.dumps(obj, sort_keys=True).encode()
        digest = hashlib.sha256(data).hexdigest()
        (self.root / digest).write_bytes(data)
        self.index["files"][digest] = digest
        return digest

    def arm(self, position, name):
        record = self.save({"candidate_id": name, "software": {"artifacts": [{"sha256": self.blob}]}})
        return dict(arm=position, candidate_id=name, record_sha256=record, cache_state="repeat",
                    output_ownership="owned", timed_operation="encode", total_cpu_budget=1,
                    options_and_control_policy_sha256=self.blob)

    def attempts(self, cell, plan):
        rows = []
        for block, order in enumerate(plan["run_order"]):
            ids = [f"{cell}-{block}-{i}" for i in range(4)]
            idle = [self.save({"process": p, "protocol": "v2", "pass": True, "thresholds": self.limits,
                               "samples": 5, "tries": [{"over": []}]}) for p in ids]
            times = {"A": 2000, "B": 2000 if plan["phase"] == "pilot" else 1000}
            records = {arm["arm"]: arm["record_sha256"] for arm in plan["arms"]}
            rows.append(dict(cell_sha256=cell, window_id=plan["window_id"], phase=plan["phase"],
                             order=order, ops=1, ns=[times[arm] for arm in order], rejection=None,
                             loaded_records=[records[arm] for arm in order], pair_id=str(block),
                             process_ids=ids, idle_sha256=idle, output_verified=True))
        return rows

    def plan(self, window, screen=None, failed=None):
        settings = dict(window_id=window, study="E0", workload="4k", phase="pilot", ops=1,
                        protocol_revision="v2", common_profile_id="llama", warmup="fixed",
                        seed=1, run_order=["ABBA", "BAAB"], planned_blocks=2, max_retries=1,
                        exclusions=["interruption"], arms=[self.burr, dict(self.burr, arm="B")])
        settings["idle_thresholds_sha256"] = self.save(dict(self.limits, sample_s=5, protocol="v2"))
        for field in ("host_manifest", "lockdown", "protocol", "harness",
                      "scorer", "workload_manifest", "case_input_hashes", "case_policies", "authorized_spans"):
            settings[field + "_sha256"] = self.blob
        aa = self.save(settings)
        arms = [self.burr, self.candidate]
        pilot = dict(aa_manifest_sha256=aa, aa_chronology_sha256=self.save(self.attempts(aa, settings)),
                     arms=arms)
        for name in ("native_ledgers", "parity", "negative_controls", "timer", "stability",
                     "aa_review", "wall_time_report"):
            receipt = dict(check=name, passed=name != failed, evidence_sha256=self.blob,
                           aa_manifest_sha256=aa, window_id=window)
            if name == "parity":
                receipt.update(expected_cases=120, before=120, after=120, arms=arms)
            if name == "aa_review":
                receipt["chronology_sha256"] = pilot["aa_chronology_sha256"]
            pilot[name + "_sha256"] = self.save(receipt)
        settings.update(phase="screen", arms=arms, pilot_sha256=self.save(pilot),
                        primary_metric="saved_us", expected_benefit="EI", stop_rule="fixed",
                        stability="reviewed", uncertainty="descriptive", min_saved_us=None,
                        max_p95_us=None, max_peak_rss_bytes=None, noise_measure="median_absolute_us")
        if screen:
            settings.update(phase="confirmation", screen_sha256=screen, primary_claim="4k",
                            planned_blocks=12, run_order=["ABBA", "BAAB"] * 6, uncertainty="median-12")
        cell = self.save(settings)
        self.index["plans"].append(cell)
        return cell, self.attempts(cell, settings)

    def record(self, cell, attempts):
        chronology = self.save(attempts)
        review = self.save(dict(cell_sha256=cell, chronology_sha256=chronology, passed=True))
        result = dict(cell_sha256=cell, chronology_sha256=chronology, independence_verified=True,
                      independence_review_sha256=review)
        for arm in "AB":
            result[arm + "_metrics_sha256"] = self.save(dict(
                cell_sha256=cell, arm=arm, operation_ns=None, peak_rss_bytes=None))
        self.index["results"][cell] = self.save(result)

    def run_report(self, action="report"):
        index = self.root / "index.json"
        index.write_text(json.dumps(self.index))
        output = io.StringIO()
        evidence.replay(index, action, output)
        return output.getvalue()

    def test_replay_and_independent_pairs(self):
        screen, rows = self.plan("first")
        self.run_report("check")
        self.record(screen, [dict(rows[0], rejection="interruption", process_ids=[]), *rows])
        cell, rows = self.plan("second", screen)
        for i, row in enumerate(rows, 1):
            row["ns"] = [1000 + i * 1000 if arm == "A" else 1000 for arm in row["order"]]
        self.record(cell, rows)
        report = self.run_report()
        self.assertEqual(report, self.run_report())
        first, second = csv.DictReader(io.StringIO(report), delimiter="\t")
        self.assertEqual((first["ratio"], first["saved_us"], first["rejected"]), ("2.0", "1.0", "1"))
        self.assertEqual((second["lower_us"], second["upper_us"]), ("3.0", "10.0"))
        self.assertEqual((second["B_p95_us"], second["recommendation"]), ("", "defer"))
        rows[-1]["pair_id"] = rows[0]["pair_id"]
        self.record(cell, rows)
        with self.assertRaisesRegex(ValueError, "12 independent pairs"):
            self.run_report()

    def test_failed_pilot(self):
        self.plan("first", failed="timer")
        with self.assertRaisesRegex(ValueError, "timer"):
            self.run_report("check")

    def test_cross_contamination(self):
        cell, rows = self.plan("first")
        for change in (dict(phase="pilot"), dict(window_id="another"), dict(cell_sha256="other"),
                       dict(process_ids=rows[1]["process_ids"]), dict(idle_sha256=rows[1]["idle_sha256"]),
                       dict(loaded_records=["wrong"] * 4), dict(output_verified=False)):
            with self.subTest(change=change):
                self.record(cell, [dict(rows[0], **change), rows[1]])
                with self.assertRaises(ValueError):
                    self.run_report()
        (self.root / self.blob).write_bytes(b"swapped artifact")
        with self.assertRaisesRegex(ValueError, "Changed file"):
            self.run_report("check")

    def test_same_window_confirmation(self):
        screen, rows = self.plan("first")
        self.record(screen, rows)
        self.plan("first", screen)
        with self.assertRaisesRegex(ValueError, "fresh window"):
            self.run_report("check")


if __name__ == "__main__":
    unittest.main()
