# Burr design

**Architecture and behavioural contracts · Proposal 0.1 · 16 December 2026**

## D1. A shared tokenizer before EI 5b-1

> A released Burr library and a qualified ExpressoInference integration are prerequisites for EI 5b-1. A request through the new engine must feed exactly the same token IDs to the model as the qualified engine feeds it today.

This proposal revises the timing in section 6 of the Burr concept. ExpressoInference (EI) is the first consumer. NNJava can adopt the library independently. The first release covers the tokenizer behaviour needed by EI's qualified Llama 3.1 8B path, including decoding committed output for streaming.

### Who decides what?

| Owner | Responsibility |
| --- | --- |
| Burr | Validate tokenizer definitions, implement encoding and decoding, identify the effective rules and maintain the reusable compatibility suite. |
| ExpressoInference | Validate the model, prepare prompts, select controls, check capacity and run generation. Own chat rendering in 5b-2, stop handling, receipts and cache reuse. |
| NNJava | Prepare records, select training conventions, construct labels and loss masks, train the model and bind the tokenizer to datasets and checkpoints. |
| Barista | Enforce admission and permitted uses, select a compatible EI build, isolate requests and present engine results. |
| Cupping | Inspect the artifact independently and report findings and coverage. Keep the scanner independent of the tokenizer runtime. |

### What counts as finished?

Burr ships a standalone Java 25 runtime and versioned evidence. EI Phase 5x then pins that release, qualifies the switch and records the dependency. Larry authorizes each release separately. The roadmap defines both decisions.

Incremental encoding, allocation reduction, vector acceleration and tokenizer training have separate milestones. They can proceed independently of 5b-1.

## D2. Components and dependencies

EI and NNJava each depend on the same small Java library. The arrows below follow data through each product. The two callers may run in different processes, on different machines and at different times.

```mermaid
flowchart TD
    A["EI model loader"] --> C["Validated tokenizer definition"]
    B["NNJava dataset reader"] --> C
    C --> D["Immutable Burr tokenizer"]
    D --> E["Encode prepared inputs"]
    D --> F["Decode committed IDs"]
    E --> G["EI context and prefill"]
    E --> H["NNJava labels and packing"]
    F --> I["EI stop policy and delivery"]
```

### Distribution boundaries

| Component | Contract |
| --- | --- |
| Burr runtime | One Java 25 artifact with profile validation, identity, encoder, byte decoder and streaming text decoder. Works offline without weights, a GPU, native tools or a server. |
| Conformance bundle | Test data, expected results, provenance and a reproducible comparison procedure pinned to a Burr release. Native reference tools run only when preparing or independently checking evidence. |
| Consumer adapters | EI converts GGUF fields. NNJava converts its saved definition. Each owns format-specific limits, policy choices, errors and evidence for its input. |

Burr imports neither consumer. A model export may use NNJavaBridge to preserve metadata and token-to-row associations. A standalone EI load has no bridge dependency. The first release needs no package for training a tokenizer.

## D3. From GGUF metadata to a definition

EI opens and validates the GGUF, checks the artifact identity and obtains bounded metadata from the same revision it will execute. Burr accepts data supplied by the caller. EI alone handles the file and tensor offsets.

### What the adapter must preserve

| Input | Required behaviour |
| --- | --- |
| Profile and text rules | Name the supported algorithm and pre-tokenization variant. Carry normalization, character ranges, byte mapping and unknown-input behaviour explicitly. |
| Vocabulary | Retain exact piece bytes, numeric IDs, token types and any effective scores. Preserve order where order assigns IDs. |
| Merge rules | Preserve pair representation, rank and tie behaviour. Reject ambiguous or unresolved rules outside the qualified profile. |
| Controls and defaults | Give each supported role its ID and record defaults for insertion, recognition and decoding. Distinguish absent metadata from explicit values until the profile resolves them. |
| Model dimensions | EI verifies the vocabulary against the model's input embedding and output head, including any documented padding or shared rows. Burr verifies that IDs are legal within the definition. |

### Construction and ownership

1. EI bounds counts, lengths and totals before materializing arrays. It rejects inconsistent types and duplicate metadata keys that could change interpretation.
2. Burr checks its own limits and invariants, resolves documented defaults and rejects unsupported semantics. A model-supplied string cannot select arbitrary Java code or an executable expression.
3. Burr copies or takes exclusive immutable ownership of the validated data. Later mutation or closure of an EI mapping cannot alter a live tokenizer. Only then can EI expose the capability.

T0 in the roadmap fixes the actual supported fields, limits and default rules from the qualified engine. A missing or unknown variant has an explicit result. A similar-looking family name cannot select the closest profile.

## D4. The Java contract

The proposed Java API uses an immutable `TokenizerDefinition` and a thread-safe `Tokenizer`. A caller passes `EncodeOptions` for each request and creates a `StreamDecoder` for each output stream. T1 freezes the exact signatures.

| Operation | Promise to the caller |
| --- | --- |
| Prepare | Validate once. Return an immutable tokenizer, resolved profile, definition identity, vocabulary bounds and supported operations. |
| Encode | Take prepared text and explicit options. Return caller-owned `int[]` IDs in order. The array length is the count. Include all selected control tokens. Empty text still follows the recorded insertion rules. |
| Count | If exposed, return exactly the length of encoding the same input with the same options. A caller can always derive it from the result. |
| Decode bytes | Map valid IDs to the selected piece bytes, preserving partial characters and the chosen treatment of control IDs. |
| Decode text | Decode a complete sequence or accept chunks of IDs on a stream. Use the same finalization policy for both paths. |
| Inspect | Expose version, profile and identity as immutable values. Support diagnostics without disclosing prompts, vocabulary entries or model content by default. |

### State and failure

A stream starts open. Accepting IDs keeps it open. Finish, abort or failure closes it permanently. Each call owns its mutable buffers. A later call cannot change an earlier result. Session state, cached text, decoder tails and temporary storage have explicit owners and lifetimes. No global prompt cache is permitted.

Classify failures by invalid definition, unsupported rule, incompatible options, malformed input, unknown ID, exceeded limit or invalid stream state. Return a stable category and safe position where available. Use byte offsets for byte inputs, UTF-16 indices for Java strings and token indices for ID sequences. Label the unit.

An encoding failure publishes no usable partial sequence. A streaming failure closes the decoder and reports the error. Already delivered committed output cannot be withdrawn. EI records the finish reason and handles release of its own resources.

## D5. Encoding controls and streaming output

### One authority for special tokens

EI chooses the input mode and the controls a request may use. Burr applies those choices exactly. Inventory the current handling of beginning-of-sequence (BOS), end-of-sequence (EOS) and end-of-turn tokens before moving the code. Preserve each existing entry point's defaults.

| Case | Expected contract |
| --- | --- |
| Raw user input | A marker typed by a user must follow the declared literal or recognition policy. The caller cannot gain permission to insert a control merely by spelling its text. |
| Rendered chat | EI 5b-2 owns the restricted renderer and indicates which controls are intentional. Track their origin through rendering. Avoid enabling recognition globally over mixed, untrusted text. |
| Automatic BOS | One layer decides on insertion. If a renderer already supplies the required control, EI selects the corresponding encoding options. Compare the entire ID list, including the first position. |

Preserve the qualified path during extraction. If existing behaviour conflicts with the intended control policy, surface the discrepancy for a separate decision. Do not silently correct it by changing the reference. Ordinary adjacent text must retain the full-input splitting and merge behaviour.

### The commit boundary

Only committed IDs reach Burr's visible stream decoder. EI discards speculative drafts, handles EOS and withholds output that could still match a stop string. A request that ends or is cancelled cannot leave decoder state for the next request.

Suppose two tokens carry the UTF-8 bytes `E2` and `82 AC`. The first emits no text. The second completes the euro sign, which must appear exactly once. Cancelling between the two must emit neither a replacement character nor a partial sign. A normal finish resolves an incomplete final sequence under the agreed policy. An abort discards the pending suffix. Reject writes after either terminal state.

For every legal chunking, joining emitted text through normal finish must equal full decoding of the same committed IDs before stop filtering. Separately compare emitted bytes. A text round trip can conceal a changed ID or a byte replacement.

## D6. Identity, receipts and replay

> Burr's definition digest identifies rules. A Burr version identifies the implementation. A prompt ID sequence shows what the model actually received. Replay needs evidence for each.

### Proposed EI receipt mapping

| Logical field | Producer and interpretation |
| --- | --- |
| Existing tokenizer digest | EI retains its current field and exact meaning. T0 checks what it covers. Reuse it for Burr's definition identity only if the schema and bytes are identical. |
| Definition identity | Burr supplies a schema identifier and SHA-256 of the effective definition. If EI's existing digest has another meaning, carry this separately. |
| Burr version | EI records the actual runtime version beside DynamisMLKernels and DynamisGPU. Retain artifact SHA-256 and coordinates in the linked build manifest. |
| Invocation and input | EI records effective controls and decoding options. Bind the ordered prompt IDs and their count to the existing replay evidence. A digest alone cannot reconstruct a prompt. |
| Model and renderer | EI binds the model digest. For chat, add selected template name, exact template digest and renderer version. Mark renderer fields inapplicable for raw input. |

### A stable definition across containers

Use a versioned canonical record with a domain tag, fixed field order, explicit presence markers, typed lengths and a fixed byte order. Hash resolved values, ordered vocabulary and token types, ranked merges, text and Unicode rules, control defaults, fallback and decoder behaviour. Encode raw bytes losslessly. Exclude paths, timestamps, prompt text, library version and per-call overrides.

Freeze the encoding schema and independently computed test vectors at T1. Reordered metadata with identical semantics must keep the digest. A swapped ID pair or changed rank must change it. An implementation upgrade that preserves semantics can retain the digest and change the recorded version.

Reject conflicts with a declared expected identity. For older models, record when the identity was derived solely from the loaded data. A derived digest gives no independent proof of training provenance.

## D7. Proving that the switch changes no output

Burr owns the reusable llama.cpp comparison suite. EI retains the model-specific evidence and tests the public engine path. These checks answer different questions and should fail independently.

| Existing EI material | Proposed disposition |
| --- | --- |
| `LlamaTokenizer.java` | Extract the qualified logic into Burr. Keep only a thin EI adapter or compatibility facade where the caller contract requires one. Keep the old implementation in the baseline revision for comparison. |
| `TokenizerParity.java` | Move the general comparison logic to Burr. Keep an EI integration test that constructs the tokenizer from real model metadata and compares the engine's actual IDs. |
| `src/test/tokenizer/` | Transfer the reusable reference cases, character ranges and regeneration procedure to Burr with provenance. EI consumes a pinned test bundle. Preserve EI-specific cases locally. |
| `bench/fixtures/` | Keep `tokens-4k.csv` and `tokens-32k.csv` in EI. Verify checksums and ordered IDs against the original prompt text through the new path. |
| Four frozen logit captures | Keep all four in EI. Compare bytes for 4K and 32K in default and fast exact modes. Keep the original baselines. |

### Test the path from text to prefill

An engine can pass a capture test by feeding saved IDs directly into prefill. That test cannot detect a broken tokenizer. Also run from the original prepared text, observe the IDs at the model boundary and compare every position with the baseline. Where a capture harness requires IDs, bind that run to the just-verified sequence.

Pin the independent llama.cpp revision, definition, flags and cases. Compare old EI, Burr and the reference under matching options. A disagreement blocks the affected claim. Never regenerate expected data with the candidate to make it pass.

Demonstrate detection by swapping two IDs while preserving round trips, changing one insertion option and modifying one reference byte in disposable copies. Retain the first differing index and the failing check.

## D8. Model admission and chat rendering

The server needs one authoritative answer about the prompt it will execute. Barista obtains this from EI. Burr never selects a chat template, evaluates Jinja, scans a GGUF or grants permission to load it.

### Follow one imported model

1. Cupping examines the staged artifact and supplies independent findings, scope and template identities. The scanner can operate without Burr or EI.
2. Barista checks that evidence against policy, the exact staged revision and intended use. It passes eligible bytes to EI for a separate compatibility check.
3. EI validates the same artifact, constructs the definition through Burr and checks model compatibility. It reports the effective tokenizer identity, Burr version and available capabilities.
4. For chat, EI selects the explicitly approved template, renders it under restricted operations and reports the selection, renderer version, exact prompt IDs and length. Barista verifies the selection before service.
5. Barista binds these results to the admission decision. A changed engine, tokenizer or renderer triggers compatibility and use-policy reassessment. Reuse previous scanner evidence only where it still covers the same artifact and required checks.

### Test a misleading success

Suppose a model contains an approved default template and an unreviewed named template. They produce identical token IDs for a short greeting. Matching outputs on that example cannot establish which template EI chose. The test must check the selected name and digest, and verify that an unauthorized request is withheld.

If the engine cannot prove the selection, withhold that chat capability. Raw use requires its own approval. An unchanged Burr digest cannot overrule a changed template or a new restriction.

### Avoid secondary tokenizers

Barista asks EI for prompt counts, context checks and generation. Cupping can compare static metadata to reviewed references independently. Neither needs a second runtime tokenizer or a new direct dependency on Burr.

## D9. Incremental encoding and performance

Burr owns tokenizer optimization. EI owns the execution decision and measures end-to-end benefit. A streaming decoder consumes committed output IDs. Incremental encoding revisits an edited prompt. Only the former is needed for 5b-1.

### Two decisions on every edit

| Step | Owner and invariant |
| --- | --- |
| Prepare | EI supplies the new rendered input, options and authorized controls. A new turn can rewrite the previous ending. |
| Restart encoding | Burr checks the prior state, definition and option identities. Find a split whose preceding tokens are provably unchanged under normalization, splitting and special-token matching. Fall back to full encoding when uncertain. |
| Reuse computation | EI compares the new IDs with the IDs actually represented in the key/value cache. Apply model, execution, position, page and isolation constraints to the longest matching prefix. Prefill the remainder. |
| Compare | Burr's result must equal a full encode. EI checks numerical equivalence under its existing execution contract using equivalent initial cache state. |

Appending a letter can extend a word, a digit can change grouping, and an edit can complete a control marker. A fixed character overlap is insufficient without a proof for the profile. Even a full re-encode can leave most cached model computation reusable.

### Optimize only the measured remainder

At 4K and 32K, separate rendering, encoding, cache matching, prefill and time to first token. Compare hits and misses with identical histories. Try primitive buffers and reusable workspaces first, then bounded memoization of exact pieces and an optional Vector API ASCII path with scalar fallback.

Measure temporary allocations separately from returned results. Claim zero allocation only for a defined operation after warm-up and within specified buffer limits. Keep the full scalar path as the reference. Bind any memoization to the effective rules, options and permitted session scope. Never share prompt-derived entries across users.

## D10. Training with the same definition

NNJava can adopt Burr without installing EI. It selects the tokenizer, freezes its definition for a run and records the identity in the dataset manifest and checkpoint. If a pre-tokenized dataset declares a different identity, stop before training and explain the mismatch.

### Follow one supervised example

1. NNJava prepares a conversation and its target answer. It records the formatting convention and which text contributes to the loss.
2. Burr encodes the prepared record with explicit controls. If source spans are supported, it identifies their coordinate units and any ambiguous mappings. NNJava decides how to handle a token that crosses the answer boundary.
3. NNJava packs sequences and builds masks, labels and positions. It records packing and shuffle settings separately from the tokenizer definition.
4. At export, preserve the association of every ID with the learned embedding and output row. An optional NNJavaBridge conversion can verify that association and the definition identity.

### Evidence at the handoff

| Check | Pass condition |
| --- | --- |
| Independent records | A batch returns the same IDs per record as separate calls in input order, including empty records. Parallel execution cannot create merges across documents. |
| Training equivalence | A fixed dataset and policy reproduce packed IDs, example boundaries, labels and loss masks. Reloading preserves the identity. |
| Shared prompt | Encode the same prepared prefix up to the generation point in each product. Compare both to independent expected IDs. Slicing the answer off an already encoded example can give a different last token. |

### A separate future capability

Training a tokenizer means learning a vocabulary or merge rules. A future Burr trainer could emit a frozen definition. NNJava would select the corpus and objective and train model weights. EI would consume only the runtime artifact. Adding another family requires its own reference data and consumer qualification.
