# Burr tokenizer benchmarks on the shared M4 Max

First measure the cost of producing the same ordered IDs with full Burr and native llama.cpp at 4K and 32K. Measure how much Burr varies against itself at each depth before interpreting a difference. Give Larry the actual host release time for EI even if the campaign stops early.

Use the [commission](Burr-M4-Evaluation.md), [addendum](Burr-M4-Evaluation-Addendum-01.md), [candidate inventory](Burr-Tokenizer-Provenance.json) and [scoring formats](../../bench/evaluation/FORMAT.md) together. The host procedures live in the sibling checkout under `../split-work/tools/HOST-GUIDE-FOR-BURR-BENCHMARKS.md` and `MEASUREMENT-PROTOCOL.md`. Recheck both before each window.

## What we will compare

Seven implementations can enter the Llama comparison. Six Burr experiments bring the exact-ID track to 13 candidates. Two learned tokenizers bring the total to **15 potential candidates**. The other two inventory entries are the shared Llama definition and the deferred Byte Latent Transformer model study. Repeated baselines and A/A runs reuse existing candidates.

| Implementation | Studies | What it establishes |
| --- | --- | --- |
| Native llama.cpp | E0–E4 | Ordered-ID reference, native latency and frozen Llama vocabulary for E4 |
| Burr full encoding | E0–E3 | Qualified Java baseline |
| Historical ExpressoInference | E0 | Previous Java cost if the verified build runs independently of Burr |
| JTokkit | E0, E1, E3 | Independent Java implementation with Llama parameters |
| tiktoken | E0, E1, E3 | Python binding to the Rust implementation with Llama ranks |
| Hugging Face Tokenizers | E2, E3 | Compatible CPU and corpus implementation |
| Gigatoken | E3 | Ordered-document throughput |

Record eligibility for every candidate. A missing binary, unsupported profile or failed parity check reduces the number timed. Give the exact reason and keep unmeasured candidates in the report.

## Decide what fits

Larry sets the Toronto start and hard stop and coordinates all other sessions. Record both with date and UTC offset, the approved activities, the owner and the handoff recipient. Reserve time for cleanup. During Burr's window other sessions pause builds, tests, timing, GPU work and pushes. A free lock alone grants no window. EI Gate E has its own method review and go after handoff.

1. **E0 first.** At each depth run identical-build Burr A/A and native llama.cpp versus full Burr. Next pair each eligible historical EI, JTokkit and tiktoken build separately with native and with Burr. Keep the [T0.4 single-encode measurements](../../qualification/t0/README.md#prepare-the-two-t04-timing-processes) distinct from warm E0. The existing T0.4 commands time historical EI only.
2. **E4 when the baseline and approved corpus are ready.** Give this screen priority once both exist. Fit ordinary byte BPE and SuperBPE with matched training bytes, vocabulary budgets, controls and splits. Freeze the transition rule on development data. Require exact byte recovery for all three encoders on identical held-out documents. Report token savings against both ordinary BPE and frozen Llama, memory, latency, per-domain regressions and grouped uncertainty.
3. **E1 returning sessions.** Replay the same 32 turns at each starting depth. Compare full re-encodes with Burr restart at a proven boundary and Burr widening with fallback. Charge prefix search, retries and complete output materialization. Record bytes revisited, fallback causes and worst turn.
4. **E2 CPU strategies.** Test whole-piece lookup, short-piece scanning, a compact pair table and ASCII splitting one at a time against full Burr. Check existing fast paths first. Include compatible Hugging Face results and reuse relevant E0 comparisons.
5. **E3 corpus throughput.** Preserve document boundaries and order. Run one worker, then 2, 4, 8 and the physical core count with equal total concurrency budgets. Report input MB/s, IDs/s, elapsed batch time and peak memory.

### Proposed timing budget

Use a recorded seed to shuffle six ABBA and six BAAB blocks per pair and workload. A is the baseline and B is the candidate. Each letter is a fresh process with the same operation count. Start with a conservative 90-second cooldown for CPU work, matching the shared host's GPU practice. These are planning choices. Freeze the actual values before collecting scored data. If CPU calibration supports a different cooldown, assign a new comparison and repeat the controls under it.

| E0 scope | Pair and depth combinations | Fresh processes | Minimum cooldown plus 5-second idle samples |
| --- | ---: | ---: | ---: |
| One pair at one depth | 1 | 48 | 1 h 16 min |
| A/A and native versus Burr at both depths | 4 | 192 | 5 h 04 min |
| All five eligible E0 implementations at both depths, including A/A | 16 | 768 | 20 h 16 min |

These lower bounds exclude setup, parity, warm-up, process runtime, idle retries and restoration. Estimate remaining time from observed process costs and allow for retries. Queue comparisons that cannot fit. Preserve incomplete blocks and their reasons. Score only complete predeclared comparisons. Repeat the strongest result in a fresh window.

## Claim the host for the entire window

Use one foreground controller for setup within the window, every cooldown, every measurement and restoration. The OS lock coordinates participating GPU clients. The marker covers EI tools that check it. Other CPU work requires the agreed pause and independent process checks.

1. Inspect `/usr/sbin/lsof /tmp/dynamis-gpu-benchmark.lock`, the marker and `ps -axo pid,etime,%cpu,command`. If a window, Java job, llama.cpp, MLX, build or benchmark is already active, leave it alone and coordinate with Larry. Never delete the lock file. Recheck the authorized time after lock acquisition because EI's helper can wait.
2. Launch the reviewed controller under the shared helper from the Burr root. The command below is a template. `BURR_DRIVER` denotes the campaign controller and `BURR_PLAN` its private schedule. The supplied scoring utility and T0.4 single-process commands cannot serve as the controller.

   ```sh
   python3 ../ExpressoInference/scripts/with-benchmark-lock.py -- \
     /usr/bin/caffeinate -i -s python3 "$BURR_DRIVER" "$BURR_PLAN"
   ```

3. First run `bash ../split-work/tools/require_wake_assertion.sh`. Verify the inherited `DYNAMISGPU_BENCHMARK_LOCK_FD` identifies the shared lock and keep it open through cleanup. Use the helper's normal Python import path. Avoid reacquiring the lock in children.
4. Run `python3 -I ../split-work/tools/require_timemachine_idle.py`. Require automatic backups off and no active backup. Confirm AC power with `pmset -g batt` and High Power mode with `pmset -g` (`powermode 2`). Stop on a failed or unreadable check.
5. In a Python `try/finally`, exclusively create `../split-work/phase3/timing-window-active` with one line giving “Burr session”, purpose, unique run ID and start time. Save its identity. Refuse an existing marker. Check ownership again before each launch.
6. Require `/usr/bin/pgrep -f 'bin/Runner[.]Worker'` to exit 1. Exit 0 means a job is running and any other status means the probe failed. Record the initial runner state. In each directory below `~/actions-runner/` run `./svc.sh stop` after rechecking for workers. Track each service affected, including partial failures.

   - `expresso`
   - `nnjava`
   - `dynamis-ml-kernels`
   - `dynamisgpu`
   - `nnjava-bridge`

7. Verify `launchctl list` has no `actions.runner` service, and check again for workers, listeners and other sessions' workloads. Stop on any conflict. Use Python for guards and capture each return code immediately. Use the system `/usr/bin/pgrep` and bracketed patterns in a script file to avoid self-matches.

## Prepare a comparison inside the window

Use an isolated research checkout on the authorized Mac. Keep private inputs, raw IDs, paths, local manifests and logs in a fresh private evidence directory outside Git.

1. Verify the native arm64 M4 Max, 128 GB, Java 25, actual binaries, source revisions and options. Use `sh bench/evaluation/mac-info.sh` and the [pinned qualification manifest](../../qualification/t0/manifest.json). Verify the original GGUF and both source-to-CSV reconstructions. Preserve the two-encode assembly at 32K. Stop an affected workload on any discrepancy.
2. Check every exact candidate against native llama.cpp before and after warm-up on the pinned suite, both prompts, all 119 snapshots in 23 sessions and the holdout. Replay the two interleave sessions separately and alternately, and reverse control policies on identical text. Compare counts, every ID, control positions and available decoded bytes. Retain the first mismatch privately. Test the scorer's negative controls and reject swapped artifacts, changed profiles and mixed cells.
3. Freeze candidate records and hash their exact bytes. Bind both record hashes, workload, host, protocol, options, seed, operation count, warm-up, canary, discard and stability rules to each comparison manifest. Use its SHA-256 for `cell_sha256`. Keep `input_sha256` common across implementations for the same input and policy. Bind E4 to all three records and the holdout manifest.

## Run one measurement

1. Recheck the deadline, lock, marker, power, wake assertion, runner state and competing work. Capture the host covariates. Wait the frozen cooldown, then run `pmset displaysleepnow` inside the window.
2. Immediately before each launch run `python3 -I ../split-work/tools/require_cpu_idle.py --out "$IDLE_FILE"` with a unique output path. Require exit 0 and a recorded v2 pass. The registered check allows at most 20% of one core per process averaged over five seconds and a one-minute load of 3.0. It retries every 10 seconds for up to 180 seconds. On failure stop the campaign, retain the offending process and proceed to cleanup.
3. Launch exactly one scheduled measurement in a fresh process. Within it, load one resident tokenizer per worker, warm up, reset the history and measure prepared input through usable owned IDs. Exclude startup, loading, IPC, disk access and diagnostic logging. Check the process status, actual output and parity. Keep cold measurements separate.
4. Check for power changes, sleep, display wake, CI activity or overlapping work. Reject contaminated evidence and stop on lost isolation. Preserve raw chronology, rejected samples and idle reports. Record `measurement_protocol` as `v2` in `environment.json` with start and end times, cooldown, `sw_vers`, JDK, binary and JAR hashes, flags, CPU and thermal state, seed, process order and each idle result.

## Restore the host and hand off

On success, deadline, failure or interruption, stop launching work and reap Burr's own children. Run cleanup in `finally` while still holding the lock. Handle termination signals through that same path.

1. Remove only the marker whose identity and contents still match this window. Preserve a foreign marker and report the conflict.
2. Restore the runners Burr stopped, using `./svc.sh start` in each runner directory. Attempt every restoration even after one fails. Verify the five services in `launchctl list` and five distinct listener PIDs from `/usr/bin/pgrep -f 'bin/Runner[.]Listener'`. If interrupted during setup, reconcile with the recorded initial state. Report any discrepancy.
3. Exit the controller and verify Burr has released the lock. After a crash, inspect the holder, marker, child processes and runner state before recovery. Resolve uncertain ownership with Larry.
4. Tell Larry the actual start and release times with Toronto offset, completed and deferred comparisons, any failed check, marker state, runner count and lock release. Flag incomplete cleanup immediately. EI uses the end time for scheduling and awaits Larry's separate go.

## Score and report

Recompute linked hashes before scoring. Use [Score.java](../../bench/evaluation/Score.java) with the documented `exact`, `pairs` and `vocab` formats. Keep the results index separate from frozen records. Report per-depth median and p95 latency, paired A/B ratio, absolute savings, uncertainty, A/A spread, allocation, parity coverage, exclusions and recommendation. Advance an exact candidate only on repeatable benefit beyond A/A variation. Report E4 compression and losslessness separately. Save the exact resumption command, remaining comparisons and evidence gaps for the next window.
