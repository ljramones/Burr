# Burr phased roadmap

**Release plan · Proposal 0.1 · 16 December 2026**

## Plan. Finish the runtime before EI 5b-1

> The deadline is entry to ExpressoInference (EI) 5b-1. By then a released Burr artifact must be available and EI Phase 5x must have qualified that exact artifact. Burr's own test results cover only the library.

### Critical path

| Stage | Owner | Exit evidence |
| --- | --- | --- |
| T0 | Burr and EI | Frozen baseline, exact profile, independent reference and transfer inventory. |
| T1 | Burr | Standalone Java 25 runtime with exact full encoding, byte decoding and definition identity. |
| T2 | Burr | Decoder for committed IDs, independent parity suite and reproducible qualification report. |
| T3 | Burr | Larry approves release. Publish, retrieve and verify the immutable dependency and test bundle. |
| 5x | EI | Pin Burr, qualify the adapter, preserve all IDs and captures, record the version and obtain Larry's engine sign-off. |
| 5b-1 | EI | Deliver committed streaming, cancellation and replay under the existing serving gates. |

### Work that can run in parallel

Start T0 from the currently qualified engine while EI continues Phase 4. Reserve the four live capture comparisons for 5x. Prepare their runner, prompt sources and access to the approved Mac early. A release-date estimate for Phase 5 does not establish a date for 5b-1.

The new dependency adds to EI's existing prerequisites. Keep the Phase 4 requirement for 5b-1 and the separate 5b-2 chat work. T4 onward covers NNJava, extra profiles and optimization. Those can proceed independently.

**Status.** This plan supersedes the optional extraction timing in Burr concept section 6. It proposes work and acceptance criteria. No stage is claimed complete.

## T0. Freeze the reference and scope

**Entry** · A specific qualified EI commit, its model revision and the reference materials used by that build are available for inspection. Burr can start with a read-only inventory.

1. **T0.1 Trace the callers.** Locate `LlamaTokenizer.java`, `TokenizerParity.java`, the contents of `src/test/tokenizer/` and both benchmark CSVs. Trace raw text, token counting, special tokens, byte decoding, benchmark bypasses and existing public APIs. Record actual paths and revisions.
2. **T0.2 Record the contract.** Identify supported profiles, GGUF fields, defaults, character data, limits, error behaviour, BOS and EOS rules, literal controls and the current tokenizer digest. Capture the Java environment, native reference revision, command flags and generation procedure.
3. **T0.3 Freeze evidence.** Bind source prompt bytes, options, ordered IDs, decoder examples and original checksums to the same model and source revisions. Locate all four frozen captures. Store only permitted fixtures and hashes in Burr. Keep weights and restricted material in their approved location.
4. **T0.4 Establish a baseline.** Run old EI against the pinned independent cases. Measure CPU-only full encoding at 4K and 32K separately from model load and prefill. Save the procedure and environment for later comparisons.

### Resolve before extraction

| Finding | Required action |
| --- | --- |
| Reference and existing EI disagree | Determine whether input preparation, options or implementation differ. Document and resolve the discrepancy before claiming unchanged behaviour. |
| Only saved IDs remain | Recover the original prompt and options from the approved harness. Decoding the expected IDs into a new prompt cannot establish the original input. |
| Coverage or redistribution is unclear | Identify the owner and keep restricted inputs local. Record a reproducible access procedure for the required comparison. |

**Exit** · A versioned manifest, a file-by-file transfer decision, passing baseline comparisons and a named EI owner for 5x. Flag subsequent EI changes against this manifest before the switch.

## T1. Extract the scalar runtime

**Entry** · T0 has identified the actual behaviour and the scope needed before 5b-1. Start from those semantics, including edge cases.

### Work packages

1. **T1.1 Establish the library.** Create the independent Java 25 build and small public contract. Pin supported inputs, the first release coordinates and dependency policy. Keep production code independent of EI, NNJava, Python, native comparison tools and GPU libraries.
2. **T1.2 Prepare a definition.** Transfer the applicable Llama 3 byte-pair encoding rules and exact character data. Validate ordered tokens, merges, controls, defaults, byte fallback and bounded sizes. Specify a versioned canonical identity and freeze independent digest vectors.
3. **T1.3 Preserve the scalar path.** Extract normalization, splitting, merge selection and byte decoding together with their original ordering rules. Keep the complete scalar operation available as the reference for later work. Defer performance rewrites.
4. **T1.4 Prove independence.** Construct the tokenizer from caller-supplied data in a clean Java process. Exercise multiple concurrent callers, mutated source arrays, empty input, invalid options, unknown IDs and bounded failures.

### Acceptance matrix

| Test | Passing result |
| --- | --- |
| Qualified inputs | Exact counts and every ID equal T0. Byte decoding matches the reference, including IDs that produce partial UTF-8. |
| Effective identity | Equivalent metadata order keeps the digest. Changing an ID, rank, control mapping or effective text rule changes it. |
| Invalid input | A stable error identifies each unsupported profile or inconsistent definition. No partial tokenizer escapes. |
| Standalone use | The candidate runtime dependency graph contains no engine or trainer. Concurrent callers reproduce the single-call result. |

**Exit** · A CPU-only build, reviewed contract and repeatable scalar comparisons. No production EI switch or library publication at this point.

## T2. Qualify streaming and independent parity

**Entry** · T1 passes against the frozen baseline. This stage completes the runtime contract required before 5b-1. It can run without reserving the inference GPU.

### T2.1 Verify committed output

Give each stream independent decoding state. Compare one-shot decoding with every split for short sequences and reproducibly varied chunks for long ones. Exercise incomplete UTF-8, control IDs, normal finish, aborted streams, double finish and writes after closure. Interleave two streams and reuse the same worker for a new request.

An abort must discard pending bytes. A normal finish must match the declared full-decoding policy. Draft selection, cancellation timing, stop matching and confirmed session release stay in EI.

### T2.2 Make Burr the reference-suite owner

Transfer the portable llama.cpp cases, comparison logic, character ranges and regeneration instructions with provenance and applicable notices. Prepare a versioned test bundle with the expected outputs. Keep native reference generation separate from production and ordinary fixture replay. Compare the candidate directly with the pinned independent implementation during qualification.

| Case family | Required comparisons |
| --- | --- |
| Text boundaries | Empty inputs, line endings, trailing spaces, digit runs, contractions, combining characters, non-Latin scripts and supplementary characters. |
| Control behaviour | Automatic insertion on and off, control-looking user text, adjacent controls and explicit recognition modes supported in T0. |
| Fault detection | Deliberately swap IDs, perturb a range or change a control option in a disposable copy. The corresponding checks must fail for the intended reason. |

### T2.3 Seal the report

Bind the candidate commit, Java version, definition identity, reference revision, options, suite hash, case counts and failures. Separate fresh oracle comparisons from replayed fixtures. Keep the first mismatch for diagnosis.

**Exit** · All required cases pass with zero differences. Each negative control failed as expected. T3 receives a candidate and evidence, with no reliance on live engine output as its sole oracle.

## T3. Release Burr first

**Entry** · T2 has passed. The proposed artifact and conformance bundle can be resolved in a clean staging environment and traced back to their source and results.

### T3.1 Prepare the release packet

| Item | Minimum information |
| --- | --- |
| Build | Exact release coordinates, source revision, Java baseline, transitive dependencies, runtime checksum and reproducible build instructions. |
| Semantics | Supported profile, identity schema, options, controls, decoder finalization, known limits and any explicit exclusions. |
| Evidence | Reference manifest, test bundle version and hash, fresh parity report, negative controls and comparison procedure. |
| Handoff | EI adapter mapping, version discovery, receipt field decision, compatibility expectations and owner of any follow-up. |

Build the same candidate twice from clean directories. Require byte-identical release archives and identical SHA256SUMS. Scan the tracked source and unpacked release for home-directory paths and run the release leak scan. Record tool versions and results with the release packet.

Use one immutable version. Do not expose a moving branch, snapshot dependency or local build path as the input to 5x. A release candidate can be checked in isolation before publication.

### T3.2 Obtain Larry's release decision

Present the exact version, artifact hashes, evidence and exclusions for approval. If approval is pending, keep the candidate staged and continue independent preparation. If a release input changes, repeat the affected evidence and present the new identity.

### T3.3 Verify actual availability

After approval, publish the reviewed bytes through the selected distribution channel. Resolve the release and test bundle using a clean cache outside the source checkout. Check hashes and run a standalone example and the pinned conformance cases. Record the source, resolved dependency graph and results.

**Exit** · A published, independently retrievable Burr release with matching digests and an explicit approval record. Pass this version to EI. A missing artifact or changed checksum blocks adoption.

Burr can finish this stage independently of EI. Any later fix needs a new approved version. Preserve the original artifacts and evidence.

## 5x. Adopt the released tokenizer in EI

**Entry** · T3 has released and verified Burr. EI has identified the engine commit that will consume it. This phase is an EI milestone placed before 5b-1. Existing engine dependencies still apply.

### 5x.1 Reconcile and pin

Compare the target engine with T0. If EI has changed tokenization, metadata interpretation or fixtures, qualify the delta first. Pin the exact published Burr Maven bundle by SHA-256 in EI’s `.github/scripts/install-bundles.sh` and pin the conformance bundle. Exercise the consumer install from an empty Maven repository. Record each archive and checksum, including the EI bundle when qualifying the complete six-bundle installation. Check the packaged dependency as well as the development classpath.

### 5x.2 Replace the implementation once

| Location in EI | Required change |
| --- | --- |
| `LlamaTokenizer.java` | Retain a compatible facade if callers need it. Build Burr input from validated GGUF data and delegate. Use the pre-switch build for comparison. Keep one production algorithm in the candidate. |
| `TokenizerParity.java` | Keep an engine integration check. Replay Burr's pinned reference cases through the actual adapter and compare with the T0 engine. |
| `src/test/tokenizer/` | Keep engine-only tests and the bundle reference. Confirm ownership has transferred before retiring duplicate reference assets. |
| `bench/fixtures/` | Preserve `tokens-4k.csv` and `tokens-32k.csv` unchanged. Exercise both the source-text path and the existing benchmark path. |

### 5x.3 Establish receipt evidence

Keep the EI record component `tokenizerDigest` and its existing text key `tokenizer.sha256`. The agreed additional record components are `tokenizerDefinitionSchema`, `tokenizerDefinitionDigest` and `tokenizerLibraryVersion`. Compare each field against its own expected value. See the [EI handoff and Gate A recipe](EI-5x-handoff.md). Record the actual Burr version beside DynamisMLKernels and DynamisGPU. Where necessary, add a distinct schema-qualified definition digest. Bind the loaded artifact to the build manifest and prove that a mismatched pin is detected.

If the complete receipt ships in 5b-1, 5x must supply and test the identity fields through a focused fixture. The full stream receipt and replay remain 5b-1 responsibilities. This avoids a dependency cycle.

**Exit to qualification** · One EI candidate delegates every affected path to the released runtime. Run the checks on the next page before closing 5x.

## Gate. Close 5x before starting 5b-1

Keep one immutable candidate throughout the decision. Run CPU comparisons first. Schedule T0.4 timing and Gate C with Larry’s go and an idle CI GPU lane on the approved M4 Max. Use measurement protocol v2 for timing and hold the shared GPU lock throughout each live capture. Record a blocked hardware check as open.

| Check | Required result |
| --- | --- |
| A. Text through EI | Original 4K and 32K prompt bytes and options produce identical counts and IDs at the prefill boundary. Both CSVs retain their original hashes. |
| B. Independent oracle | The pinned llama.cpp suite passes through the EI adapter. No required case is omitted. Exact ID agreement holds against both the old engine and the reference. |
| C. Numerical contract | Live 4K default, 4K fast exact, 32K default and 32K fast exact each match their original frozen logit bytes. Record four individual results. |
| D. Release identity | Packaged EI loads the approved Burr release. Version and digest evidence agree with the pin. A wrong version and an incompatible definition fail their respective checks. |
| E. Evidence quality | A deliberately wrong ID is caught before execution even when a saved-ID run passes. Record CPU timings and any observed regressions separately from correctness. |

### 5x.4 Make the engine decision

Bind the engine commit, model digest, Burr coordinates and hash, definition identity, suite revision, prompt and capture checksums, run conditions and results. Present the evidence to Larry for EI adoption and release approval. Reference the exact approved candidate in the engine record. Publish the consuming EI release only after the Burr release and the applicable engine approval.

If a change is needed, identify the affected layer, fix it there and rerun the dependent checks on the final candidate. Restore the previous qualified EI build if needed. Never silently switch tokenizers inside a request or replace an expected capture.

**Exit** · Checks A through E pass and Larry accepts 5x. With EI's other prerequisites met, 5b-1 can begin. It still owns live commitment, cancellation, stop handling, complete receipts and replay. Chat rendering stays in 5b-2.

## T4–T5. Training and additional profiles

These milestones can proceed independently after T3. Sequence them by the first real consumer need. They do not change the 5x gate for the qualified Llama path.

### T4 · Qualify one NNJava workload

**T4.1 Select the workload.** Choose a real training or fine-tuning dataset, a frozen definition and explicit formatting, control, masking and packing conventions. Keep a reviewed reference independent of the new encoder.

**T4.2 Integrate and compare.** Make NNJava consume the released runtime directly. If a batch API is needed, require that every record matches a standalone call in input order. Compare packed sequences, example boundaries, positions, labels and loss masks. Reject mismatched pre-tokenized data.

**T4.3 Verify the handoff.** Save and reload the checkpoint with the tokenizer identity. Compare a common prepared conversation up to the generation point with independent expected IDs. Verify the exported token-to-row mapping through NNJavaBridge when conversion is required.

**Exit** · A reproducible training example and checkpoint retain their inputs and identity. NNJava runs without EI. The engine still runs without NNJava.

### T5 · Add only the profiles consumers require

| Trigger | Required work |
| --- | --- |
| EI Phase 5 or 6 needs another variant | Inventory its metadata and semantics early. Qualify a distinct profile against its own oracle. Release Burr before the first EI release depending on it. |
| NNJava needs a different algorithm | Require a real dataset, explicit rules, reference outputs and consumer evidence. Evaluate WordPiece or Unigram independently of the first BPE profile. |
| A project needs to learn a vocabulary | Scope an optional trainer separately. Record corpus provenance, training settings and reproducibility, then reload the emitted definition using the runtime alone. |

**Exit per profile** · New cases pass and the complete existing reference suite stays green. Each affected consumer qualifies its own adapter and outcomes. Keep unsupported variants explicit.

## T6–T7. Optimize where it pays

### T6 · Incremental encoding for EI Phase 7

**Entry** · Full encoding is qualified. EI can supply equivalent multi-turn inputs and cache states. Burr can validate its text-only work before the EI cache is available.

1. Preserve a full-encoding reference. Track the previous prepared input, definition, controls and options within one permitted scope. Restart only at a proven stable boundary. Fall back to full encoding when proof is unavailable.
2. Exercise edits, appends, truncation, template changes, digit runs, Unicode, whitespace, special-token boundaries and incompatible state. Require full ID equality at every turn, including fallback.
3. EI separately compares IDs to the actual cached prefix and applies its cache constraints. Compare paired runs at 4K and 32K with the same initial state. Report hits and misses, fallback frequency, reused IDs, prefill and end-to-end latency.

**Exit** · Identical inputs reach the model, the existing numerical contract holds, and measured savings from tokenization are separated from prefill savings. Recheck isolation across users and sessions.

### T7 · Measured speed work for EI Phase 7b

| Order | Candidate and decision |
| --- | --- |
| T7.1 | Measure residual tokenization cost after T6. If immaterial, record the result and defer further changes. Evaluate training throughput separately. |
| T7.2 | Test primitive buffers, hash tables and reusable merge workspaces. Measure bytes allocated per operation, retained capacity and peak memory. |
| T7.3 | Test bounded exact piece memoization with explicit ownership and eviction. Cover cold, repeated and varied text. Prohibit cross-user reuse. |
| T7.4 | Test an optional Vector API ASCII path against the scalar reference. Force both accelerated and fallback paths, including mixed-script boundaries. |

**Exit per change** · Predeclare the relevant workload and success criterion. Retain only demonstrated improvements with exact parity and bounded memory. Release each adopted Burr change before updating its consumer.

## Sync. Proposed text for the local roadmaps

Copy the relevant passage into each project's planning queue. Preserve the existing milestone numbers. These passages describe proposed dependencies and do not authorize publishing a release.

### ExpressoInference · docs queue item 12

**Phase 5x · Adopt Burr before 5b-1.** After Burr T3 publishes a verified Java 25 release, pin that artifact and qualify the EI adapter. Add 5x to the existing prerequisites for 5b-1. Retain Phase 4 and the separate 5b-2 renderer. Keep EI responsible for GGUF validation, prompt preparation, chat rendering, execution and KV reuse.

Burr owns the reusable llama.cpp suite and character data. EI keeps adapter parity, original prompt fixtures and all four frozen captures. Require identical prompt IDs through the text path, the independent reference match and four byte-identical live results. No re-freeze. Obtain Larry's approval at each release layer, Burr first.

Preserve the tokenizer digest. Record the resolved Burr version beside DynamisMLKernels and DynamisGPU in 5b-1. Test identity production in 5x. Full streaming and replay remain in 5b-1. Assign incremental encoding, allocation reduction, memoization and the ASCII fast path to Burr. EI measures integration in Phases 7 and 7b.

### Barista · B3, B9 and B4

EI remains Barista's authority for tokenization, rendering and execution. It uses its pinned Burr release. Use EI's counts and IDs. Bind the reported tokenizer identity and Burr version to the applicable compatibility and receipt checks. Revalidate changed dependencies. Preserve the separate streaming and chat gates. Add no direct tokenizer dependency.

### Cupping · S5.3, S5.4 and S6

Keep static inspection independent of Burr. Barista passes the eligible GGUF revision to EI for its own validation, including construction of the tokenizer through Burr. Link EI's tokenizer identity and Burr version to integration evidence. Keep scanner coverage, admission and engine compatibility decisions separate.

### Burr · concept section 6

The first required consumer is EI. Complete T0 through T3, then qualify EI 5x before 5b-1. NNJava adoption and later optimization follow independently. Retain the original exactness and independence requirements.
