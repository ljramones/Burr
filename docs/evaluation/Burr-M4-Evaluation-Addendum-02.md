# Burr M4 evaluation · Addendum 02
## How to decide whether a speedup is real

**Local Codex commission · 16 December 2026 · Research only**

Apply alongside the original M4 evaluation, Addendum 01 and `FORMAT.md`. Continue from the existing checkpoint. Keep the current release and EI qualification evidence separate.

**Larry’s lockdown procedure and local measurement protocol v2 govern the machine.** Record their versions or digests. Use their existing authorization, ownership, canary, discard, idle, stability and recovery rules. Keep the pause in effect until the authorized window. Reserve the entire window, including idle periods, against concurrent EI runs, builds, corpus preparation or other benchmarks. Use only Larry’s M4 Max. This document grants no timing authorization and creates no new lock.

### 1. Decide what counts before timing

Freeze the plan before collecting scored samples. Reference shared settings once.

| Field | What to freeze |
| --- | --- |
| Claim | Candidate B, comparator A, exact workload, depth or worker count, and expected benefit to EI or NNJava. Select the primary claim before confirmation. |
| Operation | Start and finish of the timer, input representation, output ownership, cache state, concurrency and work per interval. |
| Decision | Primary metric, smallest benefit worth adopting in real units, acceptable p95 and memory costs, the A/A noise measure and the method for uncertainty. Without an agreed practical threshold, report the measured effect and leave adoption open. |
| Sampling | Warm-up and stability checks, block count, fresh-process schedule, seeded order, exclusions, maximum retries and stopping point. |
| Identity | Protocol and host manifests, both candidate digests, exact workload, controls, harness, scoring revision and all options from Addendum 01. |

Report separately how B compares with native llama.cpp and what B saves over current Burr. For EI, express the gain in time saved per request or conversation. For NNJava, report elapsed time for an equal corpus.

### 2. Prove the harness on the Mac

1. **Verify the work.** Check the native reference against both original EI CSVs. Require the parent commission’s complete ID and control checks for E0–E3 before and after warming. Recheck the timed path’s output outside the timer. Preserve the first mismatch. For E4 use byte recovery and the sealed holdout instead.
2. **Make it fail on purpose.** Run the disposable negative controls from `FORMAT.md` and Addendum 01. Check both ABBA and BAAB with known durations. Confirm that a wrong ID, missing case, changed policy, swapped artifact or mixed manifest blocks the affected claim. The scorer cannot establish which binary actually ran.
3. **Check the timer.** Use elapsed time from a monotonic clock. Consume every result so the optimizer cannot remove the work. Finish lazy conversions and join workers before stopping. Keep verification, logging, serialization and profiling outside. Measure an empty harness and compare two batch lengths to expose timer overhead. Increase batch length if overhead could explain the proposed benefit. Do not subtract an estimated overhead.
4. **Check the noise.** Run the same Burr build in both positions through the real harness, with separate but equally warmed processes and equivalent initial state. Repeat on representative latency and throughput workloads. Report the median signed difference, median absolute difference and range in the same units as the claim. Inspect order and time trends. If one position consistently wins or the noise obscures the minimum useful effect, investigate before interpreting small differences. Repeat after material harness changes. An A/A spread is a diagnostic, never a confidence interval.

Use this pilot to estimate the remaining wall time from observed block duration, warm-up, required idle time and the planned matrix. Report the estimate before the long run. Exclude pilot samples from scored results.

### 3. Keep the work comparable

| Study | What must be measured |
| --- | --- |
| E0 · 4K and 32K | Warm encoding from prepared input through usable IDs. Keep cold startup separate. Label repeated identical prompts explicitly. Use a separate pass with previously unseen, length-matched inputs from the frozen corpus to expose cache effects. A repeated-prompt win supports only that workload. |
| E1 · Session replay | Reset each trajectory identically. Carry state only within that session. Include boundary search, fallbacks, copying and complete output. Report time for the whole trajectory and per-turn tails. |
| E2 · Burr variants | Change one thing at a time. Tune on development data. Freeze the chosen configuration before looking at the holdout. |
| E3 · Ordered documents | Match total workers, including library thread pools. Count the same UTF-8 bytes and documents. Time through the last usable batch. Measure ingestion separately. Report MB/s, IDs/s and peak resident memory. |
| E4 · Vocabulary study | Preserve the matched BPE and SuperBPE training controls. Compare lossless compression by held-out source group. Report training and encoding costs separately. Keep the independent vocabulary study outside the exact-ID ranking. |

Use comparable Java 25 settings for JTokkit and Burr. Include tiktoken’s Python binding and record conversion costs. Exclude count-only calls from encoding comparisons.

### 4. Screen broadly, confirm narrowly

- **Screen.** Follow v2 for all comparisons. Where it leaves order open, balance ABBA and BAAB and randomize the block schedule with a recorded seed. Rotate candidates across the window. Warm each runtime on equivalent work. Check for continued JIT activity or drift in a separate diagnostic run. Record which arms share a runtime and which use separate processes.
- **Retain slow states.** An unusually slow valid run counts. Preserve GC, fallback and sustained slow-state observations. Show the overall distribution first and any state breakdown second. Apply objective, predeclared exclusions to whole affected blocks. Log each exclusion and replacement. On loss of the lock, stop and follow Larry’s recovery procedure. Stop at the planned limit even if the outcome is inconclusive.
- **Confirm.** Freeze the selected candidate, comparator, workload and metric before a fresh authorized window. Restart the processes, repeat the A/A check and obtain fresh paired observations. Report both windows separately. Keep exploratory rankings provisional. If making multiple formal winner claims, predeclare the family and adjust the analysis for multiple comparisons.
- **Count independent observations.** Repeated operations amortize clock overhead. They do not create independent trials. Preserve process and window IDs. When blocks share a process pair, summarize within that pair before drawing conclusions across pairs. Where drift or dependence remains unresolved, report the uncertainty as descriptive.

### 5. Score and hand back the evidence

Use the kit’s paired calculation. For each block, average the two per-operation times for each arm. Report the median of the block ratios A/B and the median paired time saved A − B. A ratio above 1 favours B. Calculate p95 from individual operation latencies in a separately identified pass if needed. Four interval totals cannot establish a request p95.

**Optional confirmation method where v2 leaves the analysis open.** For one preselected latency claim, plan 12 independent, freshly started process pairs. Obtain one median paired saving per pair using the same schedule. Sort the 12 savings. Use the third smallest value as the lower endpoint and the tenth as the upper. This gives about 96% coverage for the median under independent sampling from a common continuous distribution. Compare the lower endpoint with the required saving in the same units. Twelve blocks within one JVM do not qualify. Keep the supplied block bootstrap descriptive when its independence assumption is doubtful.

| Finding | Recommendation |
| --- | --- |
| Exact checks fail | Reject the affected profile claim. Document any separately planned restricted scope. |
| Confirmation clears the predeclared useful benefit even at the lower uncertainty bound, exceeds the predeclared A/A noise measure and respects memory and tail limits | Advance for engineering review for that workload. |
| Effect is smaller than the practical threshold, changes direction, depends on order, or remains within noise | Defer. Identify whether the evidence shows a small effect or remains inconclusive. |
| Required candidate, timing window or evidence unavailable | Mark unmeasured and preserve the resumption command. |

Return one row per candidate, reference and workload with parity coverage, cache mode, valid and rejected blocks, independent pair count, median, p95, absolute saving, ratio, uncertainty, A/A spread, memory and recommendation. Include the frozen plan, provenance, raw chronology, rejection log and **one local command that regenerates the tables from saved evidence without rerunning benchmarks**. Verify regeneration locally. Keep sensitive inputs and raw IDs private.

### Method references

- [Kalibera and Jones · Rigorous Benchmarking in Reasonable Time](https://kar.kent.ac.uk/33611/45/p63-kaliber.pdf) on repetition across execution levels.
- [Barrett and colleagues · Virtual Machine Warmup Blows Hot and Cold](https://arxiv.org/abs/1602.00602) on checking warm-up behaviour.
- [OpenJDK JMH · Dead code elimination](https://github.com/openjdk/jmh/blob/master/jmh-samples/src/main/java/org/openjdk/jmh/samples/JMHSample_08_DeadCode.java) on consuming results.
- [Order statistics and confidence intervals for a median](https://kam.mff.cuni.cz/~tyomkyn/teaching/PS1_2026/PS1_Lecture12.pdf#page=3) for the optional confirmation calculation.
