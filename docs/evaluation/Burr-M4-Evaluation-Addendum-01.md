# Burr M4 evaluation · Addendum 01

**From Larry Mitchell to local Codex · 16 December 2026 · Research only**

Apply this addendum to `Burr-M4-Evaluation.md` and the accompanying kit. Continue from the current checkpoint. Add JTokkit and tiktoken to the original comparison and make every result traceable to the implementation and tokenizer definition that produced it. The optional `Burr-Tokenizer-Provenance.json` is a starter inventory. This document is sufficient on its own.

**Preserve the original constraints.** Run all setup checks, correctness tests and measurements on Larry's 128 GB M4 Max in the authorized local window under protocol v2 and the existing host coordination rules. No cloud runs. No new release gate, production dependency, release authorization or change to Burr 0.1.0, EI 5x or their frozen evidence. This addendum gives no permission to interrupt an existing benchmark.

## 1. Extend the comparison

| Study | Change | Required comparison |
| --- | --- | --- |
| E0 · Full encoding | Add JTokkit and tiktoken as independent implementations of the same Llama 3.1 profile. | At both 4K and 32K, pair each eligible implementation separately with native llama.cpp and with full Burr. Include Burr A/A. |
| E1 · Returning sessions | Add both as full re-encode controls on the same ordered snapshots. | Charge each arm for producing the complete usable ID sequence. Preserve the Burr incremental comparisons and report prefix reuse separately. |
| E2 · CPU strategies | Use compatible E0 results as context for the Java and native comparisons. | Keep the existing Hugging Face and Burr experiments. A wrapper or an upstream-inspired prototype gets its own identity. |
| E3 · Corpus throughput | Add both to the ordered-document comparison. | One worker first, then the original worker sweep at equal total CPU budgets (2, 4, 8 and the available physical core count). Record actual internal and external concurrency. |
| E4 and E5 | Extend provenance only. | Keep frozen Llama, matched BPE and SuperBPE separate. Preserve the deferred BLT model study. |

The reference remains the exact native llama.cpp build and approved Llama 3.1 8B Instruct Q4_K_M GGUF from the local suite. Keep old EI as the historical control where available. Give each new candidate a disposition even if it cannot qualify.

## 2. Implement two thin adapters

**JTokkit · Knuddels GmbH · Java.** Pin the actual [JTokkit release](https://github.com/knuddelsgmbh/jtokkit) and `com.knuddels:jtokkit` JAR. Use `GptBytePairEncodingParams` and `registerGptBytePairEncoding` where supported. A class implementing the library's interface with a replacement BPE algorithm would be a separate implementation. Check the Java splitting pattern, regex flags, Unicode classes, byte-key mapping, special IDs and rank semantics. Use the same Java 25 installation and comparable JVM settings as Burr. Record the public result container and any conversion to owned IDs.

**tiktoken · OpenAI · Rust core with Python binding.** Pin the actual [tiktoken release](https://github.com/openai/tiktoken), Python interpreter, wheel and loaded native extension. Use [Meta's Llama tokenizer](https://github.com/meta-llama/llama-models/blob/main/models/llama3/tokenizer.py) as a guide to construct a Llama-specific `tiktoken.Encoding` with the exact splitting pattern, mergeable byte ranks and special IDs. Take the actual values from the pinned 3.1 definition, since upstream defaults may differ. Set the [special-token policy](https://github.com/openai/tiktoken/blob/main/tiktoken/core.py) explicitly. Use ordinary encoding for literal text. In the control fixture recognize only the authorized end-of-turn marker. Account for Python binding and ID materialization costs. A separately measured direct Rust route requires its own row and build identity.

### Establish equivalence before timing E0–E3

1. Use an authoritative, revision-matched tokenizer definition or a verified lossless conversion. Record its origin and conversion procedure. Check the complete ordinary byte-to-ID mapping, merge behaviour, control roles and defaults. A GGUF pair-merge list cannot simply be reinterpreted as a byte-string rank table. A stock OpenAI encoding such as `cl100k_base` or `o200k_base` cannot substitute for Llama.
2. Make each library do its own splitting and encoding. Keep the full-implementation comparison independent of Burr's splitter, merge loop and outputs. If a shared preprocessing stage proves useful, report a separate component experiment and identify the shared code.
3. Apply the parent commission's checks to every exact-profile arm, including all 119 synthetic snapshots, the pinned reference suite, both original prompts and held-out documents. Verify ordered IDs, counts, control positions and available byte decoding before and after warm-up. Reverse the same-visible policy order. Keep explicit wrapper-inserted controls separate from bare API timings.
4. A required mismatch fails that exact-profile claim. Record the first divergent case, position and reason. Report unsupported settings and unavailable packages explicitly. A separately predeclared restricted subset may be reported with its denominator and exclusions. Never promote it to full parity or choose the subset by dropping failures.
5. Use resident processes. Exclude startup, model loading, serialization, IPC and file I/O from warm encoding. Include work needed to deliver an equivalent usable result, and state where native conversion happens. Keep API-only microtimings separate. Preserve the parent protocol's pairing, uncertainty and reporting requirements.

## 3. Record the provenance of every tokenizer

Create a versioned inventory under the existing local evaluation evidence directory. If using the JSON starter, copy the record template for each seed. Treat source links as leads, verify them locally and complete the fields that apply. Add a record for each extra variant actually evaluated. Register every reference, historical build, external library, research variant, trained vocabulary and deferred candidate. Give each distinct implementation, adapter, profile and execution route a stable identity. Two rows may share the same definition while using different software. For example, credit OpenAI for tiktoken, Meta for the Llama vocabulary and the actual GGUF publisher for the local conversion when the provenance supports that attribution.

| Record | Fields required for a measured candidate |
| --- | --- |
| Origin | Candidate ID, display name, study, role, upstream author or organization, canonical repository URL, paper or method source where applicable, original implementation or local adaptation, parent candidate and change description. |
| Source and rights | Release version or unreleased state, tag where present, full source commit, local patch digest, retrieval source and date, code license and notice reference. Record model, tokenizer and dataset terms separately. Verify against the pinned revision. |
| Executed software | Package coordinates, filename and SHA-256 of the loaded JAR, wheel, native library or executable as applicable. Include dependency lock, adapter revision and digest, build command, flags, runtime versions, architecture and invocation route. |
| Definition | Source model and revision, GGUF or vocabulary artifact hash, vocabulary size, ordered ID mapping, merge or rank digest, text rules and Unicode data, special IDs, defaults, effective definition digest and schema. Preserve the existing EI digest with its original meaning. |
| Invocation and data | Actual raw/control/BOS/EOS settings, normalization, authorized spans, byte handling, worker and cache settings, preparation steps, workload manifest and input hashes. Link each setting to its applicable case or timing cell. |
| Learned tokenizers | Trainer implementation and revision, data origin and permitted use, train/development/holdout split hashes, seed and ordering, vocabulary and control budgets, training settings and learned artifact hashes. For SuperBPE include the transition rule. |
| Evidence | Host manifest, protocol revision, parity status and counts, exclusions, first mismatch where applicable, timing files, scoring command, result and recommendation. Keep private inputs and raw ID dumps local. |

Use distinct entries for Meta's frozen definition, llama.cpp, old EI, full Burr, each Burr prototype, JTokkit, tiktoken, Hugging Face Tokenizers, Gigatoken, locally fitted ordinary BPE and SuperBPE. Credit Zhenyu Zhang and Zhichao Cao for the [Delta Tokenizer](https://arxiv.org/abs/2610.19801) and [TokTier](https://arxiv.org/abs/2607.29678) methods. Register their actual implementations separately only if run. Record BLT as deferred unless separately authorized.

**Never guess a revision or license.** Resolve released packages against their published metadata and source tags. Where a binary cannot be tied to a source commit, retain its verified package identity, hash and evidence of the gap. Label it partially traced. Record any upstream code copied or adapted with its source path and attribution. Cite a paper as method inspiration when the code is a local implementation. A missing executable hash, definition identity or workload binding prevents a reproducible speed claim. Record a reason for each unavailable or inapplicable field.

## 4. Bind the evidence and deliver the result

- Freeze each candidate record before timing, hash its exact stored bytes with SHA-256 and include both arm digests in the comparison manifest that produces `cell_sha256`. Keep mutable outcomes in a separate results index referring to those digests. For E4 bind the three records and holdout manifest to the vocabulary report. Preserve the existing TSV layouts in `FORMAT.md`. The scorer compares supplied digests. Have the local harness recompute them from the actual inputs and manifests and verify every linked artifact before scoring.
- Keep `input_sha256` common across implementations for the same verified input, profile and policy. Implementation identity belongs in the candidate record. Hashing a library version into the common input would invalidate the cross-library comparison.
- Before scoring, demonstrate that swapping a candidate artifact, changing a profile or mixing timing cells is detected. Retain earlier evidence where identities are recoverable. Mark gaps and rerun only affected comparisons and any fresh paired controls they need.
- Deliver the machine-readable inventory, immutable records, a results index, a human-readable provenance table and the extended comparison report. For each arm show origin, version, source revision, route, definition identity, parity coverage, timings versus both references where applicable, exclusions and recommendation. E4 retains its own lossless round-trip and compression criteria. Separate code provenance from the definition's origin.

Proceed under the original local commission. Continue independent work if a candidate is unavailable. Report the exact local resumption command and outstanding evidence. No replacement of the original ZIP is required.
