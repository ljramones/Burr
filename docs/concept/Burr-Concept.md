# Burr

**Project concept · Draft 0.1 · 16 December 2026**

## 1. Shared tokenization for training and inference

> Burr is a proposed standalone Java 25 library for converting text into token IDs and decoding those IDs. Its central promise is that NNJava and ExpressoInference obtain exactly the same IDs from the same prepared input, tokenizer definition and encoding options.

### The error a successful load can hide

Suppose NNJava trains a model with a small vocabulary. During export, two entries trade places while the learned weights stay in their original order. Both vocabularies have the same size. Every ID is in range. The checkpoint can still open.

| Text | ID during training | ID after faulty export |
| --- | --- | --- |
| coffee | 41 | 72 |
| tea | 72 | 41 |

In this illustrative example, asking about coffee selects the embedding the model learned for tea. Each tokenizer could even decode its own output back to the original word. Comparing the IDs across the handoff exposes the error.

### Three independent products

**Burr** would map text to IDs and back using the model's tokenizer definition. **NNJava** would use those IDs to construct training examples and learn model weights. **ExpressoInference (EI)** would use them to run a loaded model and deliver its output.

Burr would have its own repository and release cycle, with no dependency on either consumer. Other Java applications could use Burr to count tokens, inspect an encoding or prepare a corpus on their own. Burr's core would run locally on a CPU with no model weights, GPU runtime, Python installation or server.

**Status.** This document proposes an ownership boundary for review. It authorizes no implementation, repository extraction, new dependency or roadmap change.

## 2. Who owns each decision?

NNJava and EI decide what to encode and how to use the resulting IDs. Burr applies the selected tokenizer to the exact input it receives.

| Decision | Burr | NNJava | ExpressoInference |
| --- | --- | --- | --- |
| Prepare text | Apply the defined normalization and splitting rules. | Select records, format examples and identify supervised spans. | Render the chosen chat template or accept raw text. |
| Load a definition | Validate vocabulary, token IDs, merge rules and supported options. | Select a tokenizer for the training run and save its definition. | Read GGUF metadata and check compatibility with the model. |
| Handle special tokens | Recognize or insert control tokens only as explicitly requested. | Choose document separators and training conventions. | Choose prompt controls and end-of-generation behaviour. |
| Encode and batch | Return ordered IDs per input and preserve example boundaries. | Pack sequences, build labels and loss masks, and schedule training batches. | Check context capacity, schedule sessions and manage the KV cache. |
| Decode output | Turn IDs into bytes and text, including partial character handling. | Decode examples for evaluation and diagnostics. | Choose committed IDs, enforce stop rules and deliver output. |
| Record identity | Describe the effective tokenizer and its behaviour. | Bind that identity to the dataset and checkpoint. | Verify the definition and record the effective identity in the generation receipt. |

### Two meanings of training

**Training a language model** belongs to NNJava. It owns tensors, gradients, optimization, checkpointing and training data policy.

**Training a tokenizer** means learning a vocabulary or merge rules from a corpus. A future optional Burr component could do that. NNJava would select the corpus and training objective, then freeze the resulting definition before model training. EI would need only the runtime library.

## 3. What travels with a model?

A tokenizer name and vocabulary size cannot establish compatibility. Burr would give each supported definition a stable identity that both consumers can check, even when the definition travels in a different container.

### Keep four facts distinct

| Record | What it establishes |
| --- | --- |
| Artifact digest | Which exact file supplied the tokenizer or checkpoint. Repackaging can change these bytes. |
| Tokenizer identity | Which token-to-ID mapping, algorithm, merge priorities or scores, text rules, special tokens and decoder the definition specifies. |
| Invocation settings | Which options the caller selected, including automatic start or end tokens and treatment of literal special-token text. |
| Prompt preparation | How messages became input text. Record template identity and rendering behaviour separately when applicable. |

The proposed identity is a digest of a versioned, unambiguous description of the effective rules. It must preserve meaningful order and resolve defaults. The description includes Unicode behaviour, byte fallback, unknown-token handling and any added-token matching rules that affect results. Record the Burr release independently so an implementation upgrade can be tested against the same definition.

### What happens when identity is uncertain?

If a checkpoint declares an expected identity and the loaded definition disagrees, the consumer should refuse the pairing and explain the mismatch. The same rule applies to a pre-tokenized training dataset tied to a different definition.

An older GGUF may have no independently recorded identity. EI could derive an identity from its metadata and compare token IDs with a pinned reference. It should distinguish observed compatibility from verified training provenance. An unsupported rule must be reported explicitly. Guessing a similar tokenizer could silently change the model's inputs.

**A matching digest alone cannot prove correct behaviour.** Independent examples with known token IDs are still required.

## 4. From training data to a served prompt

Consider an NNJava model exported for use in EI. Before accepting that handoff, run the same small, independently reviewed conversation through both products. The diagram shows a compatibility check. Each product uses its own copy of the declared tokenizer definition.

```mermaid
flowchart TD
    A["Reference conversation"] --> B["NNJava formats the example"]
    A --> C["EI renders the prompt"]
    B --> D["Burr encodes training input"]
    C --> E["Burr encodes inference input"]
    D --> F["Compare prepared text, options and IDs"]
    E --> F
    G["Independent reference IDs"] --> F
    F --> H["Record the first difference or confirm parity"]
```

### Choose the comparison point

NNJava often includes a target answer that EI must generate. Compare the same conversation up to the agreed generation point, with the same template and control tokens, before NNJava packs examples or masks labels. Encode that input on its own. Appending the answer can change a token at the boundary, so simply slicing a completed training sequence may give the wrong reference.

When a token spans both prompt and answer, Burr could report the source span where the tokenizer supports it. NNJava decides whether that token contributes to the training loss.

If the prepared text differs, examine formatting and template selection first. If the text and options agree but the IDs differ, compare definitions and tokenizer behaviour. An independent reference catches a defect shared by both consumers.

### Keep the bridge optional

NNJavaBridge would translate checkpoint metadata where needed and check that the tokenizer identity survives export. It would preserve the association between token IDs and model rows. A standalone GGUF load would use EI and Burr directly. Neither NNJava nor EI would require the bridge or the other product on its runtime classpath.

## 5. What can safely be reused?

A long conversation poses two different questions. Which token IDs can Burr keep after an edit? Which cached computations can EI reuse for the next turn? The answers can differ.

### An edit at the end of a prompt

Suppose a toy tokenizer encodes `cup` as one token and `cups` as a different single token. A user appends an `s`. The first three characters are unchanged, yet the first token must be replaced.

| Step | Owner and proposed behaviour |
| --- | --- |
| Prepare the next turn | EI renders the complete new prompt. A template may have changed the previous ending. |
| Reuse text work | Burr finds a boundary proven stable under this definition and these options. It re-encodes from there or falls back to the entire prompt. |
| Reuse model work | EI compares the resulting IDs with those actually represented in its key/value (KV) cache. It finds the longest identical prefix and reuses only the portion eligible under its model, execution, page and isolation rules. |
| Check the result | Burr's incremental IDs must equal full encoding. EI's execution must satisfy the same numerical contract as its reference path. |

Full re-encoding may still leave most of the KV cache reusable. Burr never needs to inspect a GPU buffer or hold a reference to a session page.

### Repeated text in a training batch

Burr could reuse work for repeated pieces when their boundaries, definition and options agree. Each record must still produce the same IDs as an independent call, and results must stay in input order. NNJava decides how to shuffle or pack those records.

### Streaming generated text

EI decides when a generated token is committed. Burr's decoder can retain incomplete UTF-8 sequences until it has a complete character. EI withholds text that could still form a stop string. For the same committed sequence and display settings, joining the decoded fragments must reproduce full decoding before EI applies its stop policy.

Keep mutable request state separate from the shared definition. Consumers control its lifetime. Barista must keep any memoized prompt text or token sequences isolated across users.

## 6. Adoption sequence

> The first required consumer is EI. Complete Burr T0 through T3, then qualify EI Phase 5x before 5b-1. NNJava adoption and later optimization follow independently. Both consumers retain their exactness and independence requirements.

### A narrow first candidate

Start with the Llama 3 byte-pair encoding (BPE) path already used by EI. At T4, check the same definition on a representative NNJava training or fine-tuning example. WordPiece, Unigram and learning new vocabularies are possible extensions. Each would need its own compatibility evidence.

### Evidence for a decision

| Question | Evidence worth collecting |
| --- | --- |
| Are the IDs exact? | Compare full, incremental and batched encoding with independent expected IDs. Cover Unicode, whitespace, digit runs, literal control-token text and edits across turns. |
| Does training stay equivalent? | Compare example boundaries, packed IDs, labels and loss masks for a fixed dataset and preparation policy. Verify checkpoint export and reload. |
| Does inference stay equivalent? | Preserve prompt IDs, incremental decoding and EI's four frozen logit captures at 4K and 32K in both numerical modes. |
| Do the products stay independent? | Exercise Burr alone, NNJava training without EI, and EI inference without NNJava or the optional tokenizer trainer. |

### Measure the two workloads separately

For NNJava, measure corpus throughput, allocations and peak memory with repeated and varied text. For EI, separate tokenization from rendering and prefill. Measure the remaining cost on real prefix-cache hits and misses at 4K and 32K.

EI Phases 5 and 6 can clarify additional profile requirements. Phase 7 provides the prefix-reuse use case. Phase 7b is the point to judge further speed work against measured latency. The [phased roadmap](../roadmap/Burr-Roadmap.md) defines the release and integration gates.

Keep any future extraction separate from optimization so that a change in output or performance has a clear cause.
