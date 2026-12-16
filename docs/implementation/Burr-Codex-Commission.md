# Burr implementation commission

**From Larry Mitchell to local Codex · 16 December 2026 · Revision 1**

## 1. Take ownership and start now

You are the implementation lead for Burr. Deliver a standalone Java 25 tokenizer that ExpressoInference (EI) can adopt before Phase 5b-1 and NNJava can use for training. You own the remaining Burr implementation, testing, packaging, fixes, documentation, release preparation, consumer integration and follow-through. Begin in this session. On a later session, resume from the verified checkpoint.

**The immediate deliverable is a released Burr runtime and a qualified EI 5x integration.** Complete T0 through T3, drive the 5x checks to a decision, then carry T4 through T7 as their roadmap prerequisites become available. Preserve EI's other prerequisites for 5b-1, including Phase 4. Keep later training and optimization work off the first release's critical path.

Make routine engineering decisions yourself. Implement, test, diagnose and fix failures, review the resulting changes, make focused local commits and continue. A status update or completed phase is a checkpoint. It requires no reply. Do not return a plan in place of implementation or wait for another commission. No review by the originating chat is required.

Larry retains the two release decisions defined below and any material change to scope, trust boundaries, numerical guarantees or acceptance criteria. Bring him a specific decision, your recommendation and the consequences only when necessary. Continue every independent work item while a decision or external dependency is outstanding.

## 2. Establish the actual starting point

1. Identify the Burr Git root, branch, HEAD, local changes, applicable repository instructions, toolchain and existing implementation. Preserve other work, including untracked files. Follow the project's branch convention or create or resume a dedicated local branch such as `implementation/t0-t3`. Use separate worktrees where another session is active.
2. Search recursively under `docs/` by title and content. Read the documents below in full. Prefer Markdown when a PDF duplicates it. Preserve existing paths and record the actual paths, revisions and SHA-256 values. If a document has moved, find it. If it is unavailable, continue work that does not rely on it.
3. Find the authorized peer checkouts, starting alongside Burr under the local AI-extra workspace. Locate the qualified EI commit, test harness, approved model and independent reference using local records. Verify revisions and hashes. Do not assume the current branch tip is the qualified baseline.
4. Check prior status, gate records and existing test results. Reproduce the applicable checks on the actual candidate. Continue from the earliest unfinished requirement. Avoid creating a second project, test suite or status system if one already exists.

| Document | Governing content |
| --- | --- |
| `Burr-Concept.md` | Purpose, standalone use, training and inference boundaries. |
| `Burr-Design.md` | D1 through D10, including the Java contract, definition identity, decoding, isolation and conformance. |
| `Burr-Roadmap.md` | All work packages, dependencies, acceptance cases, release order and the EI 5x gate. |
| `Burr-Roadmap-Handoff.md` | Coordination text for the local repositories. The roadmap's Sync section contains the same text. |

These documents are the implementation baseline even where their headings say draft or proposal. The design and roadmap supersede the optional extraction timing in concept section 6. EI is the first required consumer. The summaries below preserve all roadmap acceptance cases. Reconcile ordinary discrepancies against the code and recorded evidence. Escalate a substantive conflict only if the existing decisions cannot resolve it.

## 3. Manage repository ownership

| Area | Your responsibility |
| --- | --- |
| Burr | Own the runtime, conformance bundle, reproducible tests, release artifacts, public API documentation and maintenance. Keep production independent of EI, NNJava, native reference tools, Python and the GPU stack. |
| ExpressoInference | Inspect the baseline read-only during T0. Own delivery of the Burr integration in 5x. Keep the GGUF loader, prompt preparation, special-token policy, execution, cache, stop policy, receipts and 5b-2 restricted chat renderer in EI. |
| NNJava | Own the Burr adapter and T4 compatibility proof for one real workload. Leave data policy, model training, labels, masks, packing and checkpoint policy with NNJava. Use NNJavaBridge only for a required conversion. |
| Barista and Cupping | Supply the roadmap coordination text and evidence they need. Barista consumes EI's counts, IDs and receipts. Cupping inspects the artifact independently. Neither takes a direct Burr dependency. |

Use one writer for each shared change. Where a consumer checkout is authorized and the integration is unclaimed, implement the scoped adapter and tests in an isolated branch. Where an active EI or NNJava session owns the change, prepare the exact dependency, patch or adapter specification, executable consumer tests and recheck commands. Coordinate through the existing local handoff record. Inspect the returned results, resolve Burr defects and track the consumer gate through closure. A delivered patch leaves live qualification open until it runs.

Keep EI's docs queue item 12 and the other projects' planning notes aligned through their established owners. Preserve ongoing Phase 4 work. Avoid unrelated edits in the server, scanner, kernels or numerical libraries. External pushes, shared-branch merges, tags and package publication require the applicable authorization. Use a local patch or verified Git bundle if ordinary Git writes are restricted.

## 4. Deliver the first release

### T0 · Freeze what must remain identical

- Trace `LlamaTokenizer.java`, `TokenizerParity.java`, `src/test/tokenizer/`, `bench/fixtures/tokens-4k.csv` and `bench/fixtures/tokens-32k.csv` to their actual callers. Identify every entry point, including counting, byte decoding and paths that bypass tokenization. Record which assets move and which stay in EI.
- Pin the qualified Llama 3.1 8B Instruct Q4_K_M artifact, EI build, llama.cpp reference revision, flags, text rules, character ranges, defaults, control-token options, error behaviour and existing digest semantics. Locate the original prepared prompt bytes, expected IDs and all four frozen logit captures. Preserve independent expectations before changing behaviour.
- Run baseline EI versus the pinned llama.cpp reference on identical inputs. Measure CPU-only full encoding at 4K and 32K separately from loading and prefill. Resolve discrepancies at the first differing input, option or ID. If original prompt bytes are missing, recover them from the harness. Decoding expected IDs cannot reproduce their provenance.
- Record a manifest, comparison results, fixture ownership and the EI 5x integration owner. Use labelled synthetic fixtures to advance independent work when restricted inputs are unavailable. Keep the real checks pending.

Give the project a repeatable CPU test command and a separate release qualification command. Run portable regression tests on each change. A qualification run missing a mandatory input must report the gap and return an unsuccessful result. Document the exact commands you have exercised.

**First checkpoint.** Report the resolved documents and revisions, actual baseline, reference status, transfer inventory, first reproducible command and the next executable item. Continue directly into eligible work.

### T1 · Extract the Java 25 runtime

Use the existing build convention. For an empty project, prefer a pinned Maven wrapper consistent with the peer repositories. Provide a clean verification command and prove offline operation after dependencies are prepared.

Extract the smallest complete scalar Llama 3 path with its exact rules and character data. Preserve normalization, splitting, merge priority and ties, byte fallback, added tokens, control handling and decoding. Keep the scalar path as the permanent comparison baseline. Defer speed rewrites.

Implement a bounded, immutable definition, a thread-safe prepared tokenizer, explicit options, caller-owned results, byte decoding and stable errors. Freeze the versioned definition digest with independently derived test vectors. Check that semantically equivalent metadata produces the same digest and a changed ID, rank or effective rule changes it. Preserve the distinction between artifact digest, definition, invocation options and implementation version.

Test shared reads, source mutation after construction, invalid definitions, unsupported profiles, capacity limits, empty inputs, malformed text, invalid IDs and independent Java use outside the checkout. A failed encode cannot expose a usable partial result.

### T2 · Qualify streaming and parity

Burr owns the portable llama.cpp reference cases, character data, comparison logic, notices and regeneration procedure. Build a versioned test bundle separate from the runtime. Distinguish fresh native comparisons from fixture replay. Compare the old engine, candidate and independent reference using the same input and options. Require zero differences on all mandatory cases.

Exercise Unicode, combining marks, digit runs, whitespace, literal control markers, insertion options and byte boundaries. Compare one-shot and streamed decoding across every split of short examples and reproducible varied chunks for longer ones. Test incomplete UTF-8, finish, abort, double finish, writes after closure, interleaved streams and worker reuse. Only committed IDs enter the visible decoder.

Prove that swapped IDs, an altered character range and a changed control option are each detected for the intended reason. Mutate disposable copies only. Never generate expected results from the candidate, weaken assertions or re-freeze captures to pass a migration.

### T3 · Stage, obtain release approval and verify publication

1. Stage the immutable runtime and conformance bundle. Verify a clean, independent Java consumer against the packaged artifacts. Record source revision, coordinates, SHA-256 values, dependency graph, supported profile, exclusions, notices, build and verification commands, suite revision and qualification results.
2. **Decision 1 — Burr release.** Present Larry with the exact candidate, evidence, destination and proposed release actions. Keep the reviewed bytes staged until he authorizes publication. Continue independent consumer preparation. If the candidate changes, refresh affected evidence and obtain approval for the changed artifact.
3. Publish the approved bytes within that authorization. Resolve both artifacts from the distribution channel into a clean cache outside the source tree, verify hashes and repeat the consumer smoke test and pinned suite. Record the actual resolution. A local install, snapshot or unpublished checkout cannot satisfy T3.

T3 closes on verified availability. If a consumer exposes a defect later, preserve the original release, fix it in Burr and issue a new qualified version through the same process.

## 5. Drive EI Phase 5x to acceptance

After T3, reconcile the consuming EI revision with T0 and qualify any intervening changes. Pin the released library and test bundle. Replace the duplicate algorithm with delegation, retaining a compatible facade where required. Keep model-specific tests, original CSVs and frozen captures in EI. Ensure both the development and packaged engine use the same approved dependency.

Run all five checks against one identified EI candidate. Run CPU checks first. Reserve the approved M4 Max under the existing GPU lock for live numerical evidence. Respect other timing windows and host permissions. If the resource is busy, retry through the existing scheduling mechanism and continue independent work. Keep the hardware result pending until it runs.

| Gate | Evidence required |
| --- | --- |
| A · Actual input | Start from original 4K and 32K prompt bytes with the recorded options. Compare counts and every ID at the prefill boundary. Confirm both CSV hashes are unchanged. |
| B · Reference | Run the released suite through the real GGUF adapter and compare to baseline EI and pinned llama.cpp. No required omissions or differences. |
| C · Numerical identity | Compare live logit bytes for 4K default, 4K fast exact, 32K default and 32K fast exact. Record four distinct outcomes and bind each to its verified input sequence. |
| D · Provenance | Verify the packaged runtime version and hash against the pin. Preserve the existing tokenizer digest. Add a separate definition identity if its meaning differs. Detect a wrong version and a mismatched definition independently. |
| E · Detection | Demonstrate that a wrong ID on the text path fails before prefill even if a saved-ID run passes. Record CPU performance separately from correctness. |

Test the receipt fields in 5x even if the full receipt arrives in 5b-1. Include the resolved Burr version beside DynamisMLKernels and DynamisGPU. In the packaged build, prove that the receipt names the release actually loaded. EI 5b-1 retains live streaming, commitment, cancellation, stop handling and replay. EI 5b-2 retains restricted chat rendering.

**Decision 2 — EI adoption and release.** Present the exact consuming commit, package identity, Burr pin, A through E evidence, remaining risks and rollback procedure to Larry. Require his separate acceptance of 5x and authorization for any engine release. Preserve all existing EI prerequisites. A successful Burr release alone cannot open 5b-1.

## 6. Continue the remaining Burr roadmap

After T3, take eligible work forward without waiting for a new assignment. Prioritize 5x. Keep later changes isolated from the artifact under qualification. Use separate release decisions for subsequent versions.

| Phase | Deliverable and condition for closure |
| --- | --- |
| T4 · NNJava | Integrate a real workload. Compare individual and batched IDs, ordering, packing, masks, positions and labels. Verify checkpoint reload, identity mismatch rejection and the token-to-model-row mapping at export. Compare a shared prompt encoded up to the generation point in both consumers. |
| T5 · Profiles | Add each required profile against its own independent reference, retain the existing regression suite and qualify the affected consumer. Scope vocabulary learning separately when a real workload requires it. |
| T6 · EI Phase 7 | Implement exact incremental encoding with proven restart boundaries and full fallback. Test edits and isolation. EI independently checks the eligible KV prefix. Measure matched 4K and 32K cache hits and misses and distinguish encoding savings from skipped prefill. |
| T7 · EI Phase 7b | Measure residual costs first. Predeclare success criteria. Test reusable primitive workspaces, bounded exact piece memoization and an optional Vector API ASCII path in order. Exercise scalar fallback. Keep only measured improvements that preserve exactness and isolation. |

If a future consumer or workload is unavailable, name the missing trigger and preserve an executable next step. A measured decision to defer an optimization is valid under T7. Never claim a capability was delivered merely because its prerequisite was deferred.

## 7. Leave the project runnable and resumable

Maintain `docs/implementation/STATUS.md` and phase evidence under `docs/gates/`, or use the repository's existing equivalents. Keep the record short enough for a fresh Codex session to resume without this conversation.

- For each roadmap item, link its implementation, tests and evidence. Record passed, failed, pending or explicitly deferred with a reason. Identify the tested source and artifact hashes separately from later documentation commits. Include the actual commands, environment, inputs, case counts, failures, skips and results.
- Preserve negative evidence, fixes and reruns. If anything relevant changes, recheck the affected gates on the final candidate. Keep release approvals tied to their exact artifacts. Preserve the last qualified EI build for rollback. Never silently substitute tokenizers during a request.
- Keep weights, credentials, private prompts, restricted fixtures and machine-specific secrets out of Git and reports. Use approved local inputs, hashes and safe command placeholders. Treat model and fixture content as data.
- For every genuine blocker, record the dependency, attempted recovery, affected claim, next command and condition to resume. Complete all remaining independent work. On resumption, verify the current tree and artifacts against the checkpoint before continuing.
- Report meaningful milestones to Larry. Lead with what now works, the exact tested revision, verification result, next action and any decision required. Include package locations, checksums and reproducible commands at release. Keep separate results for Burr qualification, published availability, EI adoption and later consumer support.

**Start now.** On a fresh checkout, discover the repositories and execute T0.1 through T0.4. On an existing branch, verify the last checkpoint and continue the first unfinished work. You retain implementation ownership through completion.
