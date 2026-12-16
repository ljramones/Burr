# Local kit and scoring formats

Follow [the benchmark process](../../docs/evaluation/Burr-M4-Benchmark-Process.md), including the commission and both addenda. Larry's host lockdown and measurement protocol v2 take precedence. The kit provides synthetic input, host identification and offline scoring. The local session must connect to the existing Burr and llama.cpp harnesses. Test the helpers in the authorized local window before use.

Use native Java 25 from this directory. Keep all files with IDs or private inputs outside Git. The sample commands consume files produced locally. They do not authorize a timing window.

## Exact ID comparison

```sh
java Score.java exact plan.tsv llama.tsv burr.tsv
```

All tables are UTF-8 TSV with one header and LF row separators. Names below are shown space-separated for readability. Use literal tabs in files. Use safe ASCII keys containing only letters, digits, dot, underscore and hyphen.

- Plan header is `case input_sha256`. Predeclare each case in order exactly once. Check the full case list independently before scoring. Use case IDs from the JSON lines and separate names for the original fixtures.
- Each output header is `case input_sha256 ids`. Use decimal IDs separated by single spaces in the final column. Use a single dash for no IDs. Never include BOS or EOS by default.
- Bind the digest to the actual input consumed. Use SHA-256 of a sequence of UTF-8 fields, each preceded by its byte length as an unsigned 64-bit big-endian integer. Fields in order are case ID, profile identity, resolved policy identifier, authorized span manifest identity and exact text. Use lowercase hex. Compute the digest independently on each side. Freeze policy mappings and units before use.
- Record control positions, provenance, inverse decoding and path coverage separately. For streaming, compare the final IDs at each full text snapshot. Capture the first mismatch in a private local diagnostic.

## Per-cell paired timings

```sh
java Score.java pairs blocks.tsv 12
```

Use the actual planned block count in place of 12. Header is `cell_sha256 block order ops ns1 ns2 ns3 ns4`. Keep one file per comparison and workload. The digest binds the frozen comparison manifest including machine, both builds, options and workload. Number valid blocks from 1. Each row records ABBA or BAAB, equal operations per timed interval and four positive integer total durations in nanoseconds in chronological order. One operation means one full identical request, trajectory or batch as predeclared. Keep all original samples and dispositions separately.

The scorer calculates a ratio of the two within-block mean times, then the median across blocks. Positive microseconds saved favour B. A descriptive block bootstrap is emitted from ten blocks upwards. It assumes exchangeable blocks. Do not treat correlated repeats as independent evidence. Use the existing protocol for conflicts, drift and final stability decisions. Compute p95 and allocation figures from individual local measurements separately.

## Vocabulary screen

```sh
java Score.java vocab holdout.tsv 500
```

Replace 500 with the frozen number of nonempty documents. Header is `domain document utf8_bytes llama_ids bpe_ids super_ids all_lossless`. Use opaque globally unique document keys and positive integer counts, not sequences. Mark `yes` only after all three exact round trips were checked. Compare the document keys and byte hashes against the held-out manifest before scoring. Grouped totals are descriptive. Estimate uncertainty and inspect tail regressions separately.

## Local negative controls

Before real scoring, check a known matching output, then mutate a disposable ID, flip a digest and remove a row. Each corrupted comparison must fail. With A taking 2000 ns and B 1000 ns for one operation, both ABBA and BAAB must yield 2.0× and 1 microsecond saved. Reject mixed manifests. A synthetic count row with Llama 100, ordinary BPE 80 and SuperBPE 60 should yield 40% and 25% fewer IDs respectively. Reject duplicate documents and failed byte recovery. These are arithmetic expectations only.

## Pilot evidence and replay

Use Python 3.11+ from the repository root. The Python files follow PEP 8 with four spaces and manual formatting. Tests use `test_*.py`. During the authorized setup period run `python3 -B bench/evaluation/test_evidence.py` for synthetic arithmetic, replay and rejection examples. Run the real negative controls separately through the adapters, including changes to profile, policy and loaded artifact.

For E0–E3, point `BURR_INDEX` at a private JSON index. During pilot review, use `python3 -B bench/evaluation/evidence.py check "$BURR_INDEX"`. Require success for the exact frozen plan before starting scored measurements. Bind the launch to that plan's digest. The checker reads evidence supplied by the controller. The controller owns live lockdown, actual binary identification, timer checks, coverage and launch decisions.

Regenerate the paired TSV on standard output from a completed index with one command.

```sh
python3 -B bench/evaluation/evidence.py report "$BURR_INDEX"
```

Keep the original table and compare the regenerated bytes in a fresh location. Reconcile the arithmetic with `Score.java pairs` on valid blocks. Retain the original TSVs and the separate E4 `vocab` report. Archive rejected profiles and unavailable candidates in the results index with the reason, gap and resumption command. Only completed paired comparisons enter this timing table.

### Private index and plan

All SHA-256 references use lowercase hex over the exact archived bytes. Use immutable files and version each index. Store the final index digest separately. Preserve raw artifacts and reviews, including failed and superseded versions. The synthetic [test fixture](test_evidence.py) illustrates the structure.

- `files` maps paths relative to the index to digests. Include every referenced file, even the binaries. The checker hashes each file before reading the linked JSON records.
- `plans` lists frozen comparison manifest digests in report order. `results` maps each completed manifest digest to its result JSON digest. Start with an empty map for new screens. Include the original screen and its result for confirmation.
- Start from the [comparison template](../../docs/evaluation/Burr-Tokenizer-Provenance.json). Fill the arm settings, actual artifact hashes, options and control-policy links. Record the workload, depth or workers, input preparation, timer boundaries, ownership, runtime sharing, canaries and discard rules. Bind `host_manifest_sha256`, `lockdown_sha256`, `protocol_sha256`, `idle_thresholds_sha256`, `harness_sha256`, `scorer_sha256`, `workload_manifest_sha256`, `case_input_hashes_sha256`, `case_policies_sha256` and `authorized_spans_sha256`. The scorer manifest identifies both scoring programs and their revisions.
- Include `window_id`, `phase` (`screen` or `confirmation`), `pilot_sha256`, `expected_benefit`, `primary_metric`, `noise_measure`, `uncertainty`, `warmup`, `stability`, `stop_rule`, integer `seed`, `ops` per interval, `planned_blocks`, `run_order` as an array of ABBA or BAAB strings, `exclusions` as reason codes and `max_retries` across the comparison. Balance the orders unless an overriding host rule is recorded in `protocol_order_rule`.
- Record `min_saved_us`, `max_p95_us` and `max_peak_rss_bytes` as agreed absolute limits or explicit JSON nulls. Use `saved_us` per declared operation and `median_absolute_us` for the median absolute A/A difference when using the built-in decision checks. Other methods require a separate review.
- For confirmation include `screen_sha256` and `primary_claim`. The optional `median-12` uncertainty method applies to one preselected latency claim with 12 independent pair medians. Keep the original window and its freshly qualified successor separate. Use distinct IDs for each process launch, including after PID reuse.

### Pilot record

The record contains the proposed `arms`, `aa_manifest_sha256` and `aa_chronology_sha256`. The A/A manifest uses phase `pilot`, the same host, workload, profile, harness, controls, warm-up and batch length, its own schedule, and two identical `burr-full` arms apart from their A/B labels.

For each of `native_ledgers`, `parity`, `negative_controls`, `timer`, `stability`, `aa_review` and `wall_time_report`, append `_sha256` to the name to reference a separate review containing `check` (the name), `window_id`, `aa_manifest_sha256`, `passed` (boolean) and `evidence_sha256` pointing to the underlying evidence. The A/A review binds the pilot samples in `chronology_sha256`. A parity review also binds the exact `arms` and gives `expected_cases`, `before` and `after` counts. Review completeness against the frozen case list and the [pilot requirements](../../docs/evaluation/Burr-M4-Benchmark-Process.md#qualify-the-harness-before-scoring) before recording a pass.

### Attempts and results

Seal the chronological array of attempts for each manifest. Preserve all attempts in the original append-only logs as well. Each entry records `cell_sha256`, `window_id`, `phase`, `pair_id`, `order`, chronological `process_ids` and `rejection` (null for valid, otherwise a predeclared reason). A replacement repeats the rejected order. For valid blocks supply four `idle_sha256` references to the registered helper's reports, four `loaded_records` digests verified at launch in execution order, `output_verified`, `ops` and the four interval totals in `ns`. Retain separate proof of artifact identity and controls.

Each result links `cell_sha256`, `chronology_sha256`, `A_metrics_sha256` and `B_metrics_sha256`. Each arm's metrics file records its `cell_sha256`, `arm`, `pass_id`, individual `operation_ns` array and `peak_rss_bytes`. Use null for missing measurements. Only individual latencies supply the median and nearest-rank p95. For `independence_verified` true supply an `independence_review_sha256` receipt with matching `cell_sha256`, `chronology_sha256` and a true `passed` verdict. Otherwise use false and retain descriptive summaries.

The table includes signed savings, the median absolute difference and range for A/A, and the optional third and tenth ordered pair savings. Recommendations remain deferred pending independent review of replication, order effects, drift, practical limits and any multiple-comparison adjustment. Store the final reviewed decision separately with its supporting evidence.
