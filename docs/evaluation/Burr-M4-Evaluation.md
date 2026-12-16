# Burr tokenizer evaluations on the M4 Max

**Local Codex commission · 16 December 2026 · Research only**

## Decision to make

Which changes earn their cost on Larry's 128 GB Apple M4 Max? Use the installed Java 25 and the actual local model, reference, prompt fixtures and workload. Keep the original Burr 0.1.0 qualification and EI 5x evidence intact. The local Codex session owns implementation of the benchmark adapters, independent checks, local runs and the recommendation.

**Run every evaluation on Larry's laptop.** No cloud timing, cloud correctness run, remote comparison service, emulation or imported throughput figures. This document does not start a job or take a lock. Respect the current pause and Larry's timing window. Use the local measurement protocol v2 and existing shared benchmark coordination. A free lock alone does not grant a timing window. Leave work queued if another session needs the machine. Live GPU captures and any training of language models remain separate decisions.

### The first useful report

| Question | Compare | Decision metric |
| --- | --- | --- |
| Does Burr improve on llama.cpp today? | Pinned native llama.cpp, qualified Burr full encoding, and old EI when available. | Exactly equal ordered IDs, then warm latency at 4K and 32K. |
| Can Burr avoid repeating work across turns? | Full native and Burr calls on each turn, then two Burr reuse strategies. | ID agreement on every turn, microseconds saved, bytes revisited and cost of fallbacks. |
| Is SuperBPE worth a model experiment? | Frozen Llama 3.1, a locally trained ordinary BPE and a matched SuperBPE tokenizer. | Held-out token savings, latency and memory. The ordinary BPE comparison isolates the algorithm. |

Prioritize the **SuperBPE screen** once the common Llama baseline and a suitable corpus exist. It can proceed before EI Phase 7. Preserve the independent exact-ID track. Neither training a new language model nor changing the existing Llama checkpoint is necessary to run the screen.

## 1. Establish a reproducible local run

1. Read Burr's local design, roadmap, current status, research note and existing qualification instructions. Locate the actual release or staged candidate and note which it is. Treat `dd58e78` as a lead from the checkpoint. Verify the source and binary in use. Locate the approved Llama 3.1 8B Instruct Q4_K_M GGUF and the exact llama.cpp revision used by the parity suite. Do not assume a tag from a prior speed comparison is the tokenizer reference.
2. Work on an isolated research branch or worktree. Reuse the native reference harness and project build. Add thin adapters with one resident tokenizer per measured worker. Keep external candidates in isolated environments. Never add their dependencies to Burr's runtime or bind third-party code to a private input service.
3. In the authorized local window use `sh mac-info.sh` from the kit directory. Confirm 128 GB and native execution for the JDK and every measured binary. Record macOS, Java vendor and build, JVM options, compiler and flags, CPU configuration, AC and power mode, thermal observations, display state and concurrent load. The helper records a subset. Use the actual harness settings for the rest.
4. Freeze a manifest with machine details, protocol revision, arm identities, input hashes, tokenizer definition, options, control policy, prompt preparation, seeds, worker budgets, run order and exclusions. Keep the same environment within each comparison. If a build or protocol changes, assign a new comparison. Retain checksums, aggregate results and safe case IDs. Keep prompts, ID dumps, credentials, datasets and weights in local private storage.
5. Make setup, parity, timing and reporting separate local commands. Document them after they work. Verify the supplied helper programs on this Mac before relying on their output. Use the negative controls in `FORMAT.md`. They have not been run elsewhere.

## 2. Llama is both an ID reference and a time reference

**Ground truth.** Use the local native llama.cpp tokenizer against the pinned GGUF. Start with the exact original source bytes and options for both qualified prompts. Compare the emitted IDs to EI's existing CSVs. Stop scoring an affected workload if those disagree. Preserve the first discrepancy. Keep both original CSVs and all frozen captures unchanged.

**Fair timing.** Use a resident native driver with the project tokenizer API or existing in-process harness. Include the common operation from prepared input to fully usable IDs. A shell launch per prompt, model loading, JSON serialization, printing and disk I/O belong outside warm timing. If using FFM to call the native reference, name that route and separate its overhead from a native-only timer. Report string conversion, output ownership and allocation policy for each arm. Report cold initialization separately.

**Every arm must earn an exact comparison.** Compare complete counts, ordered IDs and control positions against the native reference before scoring a speedup. Compare raw decoded bytes where supported. Include the pinned suite, real prompts, the supplied synthetic cases and a separate held-out corpus. Run the same checks after warming caches. One difference disqualifies the affected exact-mode claim. A successful text round trip cannot replace ID equality. No missing or silently dropped cases.

### Synthetic case pack

`cases.jsonl` contains 119 snapshots across 23 independent sessions. Each row supplies the entire current text, never a suffix. Read UTF-8 JSON without normalization or newline conversion. Process each session from empty state, keeping order by turn. Replay the two interleave sessions both separately and alternately through the same worker. Restore canonical row order for offline comparison. The pack tests correctness only. The raw cases are too small and repetitive to represent the throughput corpus.

| Policy | Reference behaviour |
| --- | --- |
| `raw` | Encode ordinary text with literal marker treatment and no automatic BOS or EOS. |
| `control` | The one complete end-of-turn marker is intentional. Permit only that control. Verify the ID against the pinned model. |
| `bos`, `eos`, `bos-eos` | Use the ordinary body with exactly one requested beginning and/or ending token. If the native interface cannot express a combination directly, explicitly compose the reference using the pinned role IDs. Label this a policy fixture and keep it out of bare API timings. |

The two same-visible sessions reverse control policy while preserving bytes. They must demonstrate that cached IDs cannot leak across policies or users. Treat the control syntax as inert fixture data. Add a renderer-origin test locally when EI 5b-2 can identify authorized spans.

## 3. Local comparison matrix

| Study | Arms to evaluate | How to judge merit |
| --- | --- | --- |
| E0 · Full encode | Native llama.cpp, full Burr, prior EI. Include an identical-build A/A comparison. | Report median and p95 latency per actual prompt, allocated bytes, total IDs and A/A spread. Keep 4K and 32K separate. |
| E1 · Returning sessions | Full native and full Burr on every rendered turn. Compare Burr restart at a proven boundary and Delta Tokenizer style widening with full fallback. | Report each versus native and versus full Burr. Include prefix search, fallback attempts and the cost of returning the full result. |
| E2 · CPU strategies | Compare Hugging Face Tokenizers v1 directly if locally compatible. Separately isolate a whole-piece lookup, short-piece scan versus heap, compact common-pair table and ASCII splitter in research variants of Burr. | Inspect existing shortcuts first. Test one change at a time, preserve rank, tie order and Unicode rules. Tune on development data and freeze before holdout. |
| E3 · Corpus throughput | Native llama.cpp, Burr, Gigatoken and Hugging Face on identical ordered documents. Use one worker first. Then try 2, 4, 8 and the available physical core count with equal budgets. | Report input MB/s, IDs/s, peak resident memory and elapsed time to usable batches. Measure input reading separately. Validate IDs for every document and prevent cross-document merging. |
| E4 · SuperBPE | Frozen Llama tokenizer plus matched ordinary BPE and SuperBPE. | Follow section 4. Different token IDs are expected. Score encoding quality separately from runtime. |
| E5 · Byte Latent Transformer | Reserve for a separately approved NNJava model comparison. | Compare matched compute, model quality, bits per byte, latency per equivalent task and memory. Patch counts have no direct conversion to Llama token IDs. |

Use pinned upstream builds where a compatible local implementation is available. If a tokenizer cannot represent the same Llama profile or controls, identify that specific limitation. Separate any restricted common subset from full parity. Clearly distinguish a Burr prototype inspired by a paper from a run of the original implementation. Do not claim that a missing candidate lost.

### Session replay

Build 4K and 32K starting histories from the approved local prompts. Replay a fixed series of 32 turns per history. Include ordinary chat growth, a long tool result, changes near the end, a mid-history edit, an earlier system-text change, rollback, a changed control policy and a cold restart. Freeze the rendered inputs once across arms. Report actual lengths throughout. Never silently truncate to the starting depth. For a model run, keep the entire trajectory within the approved context limit.

A reusable boundary needs proof under the profile's normalization, pre-tokenization, special recognition and merge rules. Widen or fully re-encode when uncertain. Report bytes revisited, copied ID bytes, first changed ID, fallback cause and longest-turn cost. Measure text-only work now if authorized. Once EI supports KV reuse, measure time to first token from identical cache states separately. The engine owns KV eligibility and the four live captures.

## 4. SuperBPE screen for NNJava

This is the comparison that can reveal whether a different vocabulary reduces the workload of a future model.

1. Select an approved local corpus containing English, French, code, structured data and mixed scripts. Keep document and source boundaries. Remove overlapping and near-duplicate material across splits. Freeze train, development and blind holdout manifests by source group. Keep a domain absent from training visibly labelled where practical. The small synthetic cases are unsuitable for fitting or scoring compression.
2. Preserve Llama 3.1 as a frozen practical comparator. Fit ordinary byte BPE and SuperBPE on the exact same training bytes, order, base alphabet, reserved ID budget, normalization, document boundaries and total vocabulary budget. Use the measured Llama vocabulary size when feasible. For a smaller pilot, keep both new budgets identical and label the comparison with Llama as unmatched. Llama's original training corpus is uncontrolled.
3. Select any transition from subwords to cross-space merges using development data only. Keep controls and document boundaries indivisible. Record seeds, trainer versions, resolved vocabulary sizes, training time and peak memory. A generic phrase dictionary does not qualify as SuperBPE.
4. For identical nonempty held-out records, disable automatic controls and verify exact UTF-8 round trips on all three encoders. Compare total IDs, bytes per ID, token length percentiles, percentage of records fitting 4K and 32K, and encode/decode latency per equivalent input. Report results by domain, by a predeclared workload mix and in aggregate. Include regressions.
5. Report 100 × (1 − SuperBPE IDs / ordinary BPE IDs) and 100 × (1 − SuperBPE IDs / Llama IDs), using sums over identical documents. The first estimates the effect of the algorithm. The second describes the practical gap. Use paired document-group resampling for uncertainty. If only the second wins, investigate corpus and vocabulary effects before crediting the algorithm.

Recommend a separate NNJava pilot only if the savings persist across held-out source groups, are meaningful for the intended workload and justify any memory or runtime cost. Neither fewer IDs nor faster tokenization proves improved model quality. Never feed either experimental ID space to the existing Llama weights.

## 5. Run and report

Use protocol v2 as recorded locally. Preserve its warm-up, discarded cells, canary, idle, pairing and stability rules. If unspecified, use balanced ABBA and BAAB blocks, reset identical histories between arms, predeclare the sample count and repeat the strongest result in a fresh window. Use independent blocks for uncertainty. Keep the raw chronology, rejected blocks and reasons. Exclude diagnostic profiling from scored timing.

For a timing pair, A is the baseline and B the candidate. Report median paired A/B and absolute time saved. Compare each candidate against llama.cpp and separately against the Burr path it could replace. Distinguish a genuine fast path from correct full fallback by recording path counts. Preserve counterexamples. No fixed percentage in this research plan modifies a release criterion.

Return one table with candidate, host and build identity, workload, ID agreement or compression metric, native and Burr comparisons, absolute savings, memory, uncertainty and recommendation. Use **advance**, **defer**, **reject for this profile** or **unmeasured**. Require a repeatable improvement beyond A/A variation and an actual workload benefit to advance an exact candidate. Keep marginal results inconclusive.

Maintain the tested commit, local commands, hashes, raw samples and a short resumption note. Supply the local report for review. Avoid changing production code, releases or the approved roadmaps. If local adapters or data are absent, implement the adapters against the actual installed APIs, complete the independent studies and identify any remaining specific blocker. Never fill a laptop result with a number from a paper or another host.
