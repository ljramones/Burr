# Burr · Which tokenizer belongs in which comparison?

**Research note 02 · 16 December 2026 · ExpressoInference and NNJava**

When a user sends one more line after a 32K conversation, Burr could spend less time merging bytes, avoid encoding most of the conversation again, or do both. When NNJava prepares a training corpus, the more valuable improvement might be a vocabulary that represents the same documents in fewer positions. Those opportunities need different comparisons.

The [annotated reading list](Burr-Tokenizer-References.md) identifies the papers by number and links the implementation sources. This is a guide to interpreting the M4 Max study. It contains no local timing results.

## What the inventory actually contains

The 17 entries in the provenance inventory cover **one shared definition, seven implementations, six Burr experiments, two locally fitted tokenizers and one deferred model architecture**. Counting all 17 as competitors would double-count the same underlying work.

| Decision | Comparisons | Evidence that matters |
| --- | --- | --- |
| E0 · Should EI expect a change in full-prompt cost? | Native llama.cpp, historical EI if available, full Burr, JTokkit and tiktoken | Exact IDs, then absolute warm latency at 4K and 32K |
| E1 · Can a returning session avoid repeated work? | Two Burr reuse strategies against full encoding by Burr, llama.cpp, JTokkit and tiktoken | Time for the complete trajectory, worst turns and bytes revisited |
| E2 · Which part of Burr is worth changing? | Four isolated Burr changes, current Burr, native reference and compatible Hugging Face Tokenizers v1 | Where time and allocations move on unseen inputs |
| E3 · Can NNJava prepare batches faster? | Burr, llama.cpp, JTokkit, tiktoken, Hugging Face and Gigatoken | Equal documents and worker budgets, elapsed time through usable output |
| E4 · Is a different vocabulary worth a model experiment? | Matched ordinary BPE and SuperBPE, with frozen Llama as a practical reference | Lossless recovery, held-out IDs saved and domain regressions |
| E5 · Could NNJava dispense with a fixed subword vocabulary? | Byte Latent Transformer, deferred | Separate model training and quality evaluation |

## What must stay fixed for Llama

A **tokenizer definition** assigns IDs to pieces and specifies how to split text, merge symbols and handle controls. An **implementation** executes those rules. The **caller** decides what the text means, including which spans are authorized template controls. Record these three identities separately.

In byte-level byte pair encoding (BPE), ordinary text is first divided into pieces according to the profile. Within a piece, ranked merges combine eligible adjacent symbols. A change in the first split can prevent a later merge entirely. Reproducing the model’s input requires both the vocabulary and the rules.

Consider the visible string `<|eot_id|>`. In a user’s question about markup, those characters are ordinary text. At an authorized turn boundary, EI may intend a single control ID. Both can display identically after decoding. The model receives different embedding rows. A tokenizer or cache that passes a text round-trip check can still fail this test. This is why the suite reverses policy order on identical text. See P03 in the [bibliography](Burr-Tokenizer-References.md).

For E0–E3, the controlling definition is the qualified Llama 3.1 8B Instruct Q4_K_M GGUF, inventory ID `llama31-frozen`. EI’s original CSVs and the pinned native reference must agree on the two prompts before comparisons proceed. A discrepancy calls for tracing the definition, options and first differing ID. A majority vote among libraries cannot resolve it.

## The seven implementations

### llama.cpp · the native reference

**ggml-org and contributors · C++ · `llama-cpp-native`**

The [vocabulary implementation](https://github.com/ggml-org/llama.cpp/blob/master/src/llama-vocab.cpp) matters because it interprets the same GGUF family as EI. It gives us a compatibility reference and a performance baseline. Preserve the exact parity-suite build. A commit used for a GPU comparison may differ.

One useful implementation detail is the conditional whole-piece lookup. If the active profile allows it and a complete piece is already known, the encoder can avoid constructing intermediate merges. Check which branch the local build actually takes. Finding the same shortcut in Burr would redirect E2 toward a different cost.

### Historical ExpressoInference · the extraction control

**Larry Mitchell’s ExpressoInference project · Java · `ei-historical`**

The original `LlamaTokenizer` answers a question external libraries cannot. Did moving tokenization into a reusable library change the cost of the exact operation EI already performed? Compare the historical code with full Burr on the same JDK and prepared inputs. A wrapper that now delegates to Burr would compare Burr with itself. If the original path is unavailable, preserve the historical fixtures and mark this timing unavailable.

### Burr · the implementation we can change

**Larry Mitchell’s Burr project · Java 25 · `burr-full`**

Burr owns the reusable definition, encoder and decoder. EI owns prompt rendering, control selection and the decision to reuse model state. NNJava owns document boundaries, labels and training conventions. This division makes full Burr the baseline for deciding whether a proposed Burr change earns its complexity.

The relevant result is a usable sequence of IDs. A counter can skip writing the output. A reusable scratch buffer can appear fast while leaving the caller responsible for a copy. Count those costs when the caller needs owned IDs. For 32,768 Java integers, the payload alone is 128 KiB. Copying that prefix can become visible after the merge work disappears.

### JTokkit · another Java implementation

**Knuddels GmbH and contributors · Java · `jtokkit-java`**

[JTokkit](https://github.com/knuddelsgmbh/jtokkit) lets callers register parameters for its BPE implementation. With the same Java 25 runtime as Burr, a difference can point us toward text splitting, rank lookup, allocation or output representation. A time difference alone cannot isolate which one.

**A concrete compatibility issue comes first.** The [usage guide](https://jtokkit.knuddels.de/docs/getting-started/usage) documents rejection of recognized special tokens by `encode`. The ordinary-text path can treat marker spellings literally. Check the pinned version before claiming that the library can emit an authorized end-of-turn ID. If the adapter must insert it, publish the cost and parity of that composed path separately. Keep any predeclared ordinary-text comparison clearly scoped.

### tiktoken · a bridge to Meta’s implementation

**OpenAI · Rust core and Python interface · `tiktoken-python`**

[Meta’s Llama code](https://github.com/meta-llama/llama-models/blob/main/models/llama3/tokenizer.py) constructs a [tiktoken encoding](https://github.com/openai/tiktoken) with model-specific byte ranks, splitting rules and special IDs. P02 explains the vocabulary’s origin. This makes tiktoken worth testing even though EI consumes GGUF.

There is a conversion question hidden here. A table that ranks pairs of symbols and a table assigning ranks to byte strings describe different objects. Verify the conversion and the complete mapping. Choosing a built-in OpenAI vocabulary would change the model inputs. If tiktoken diverges, inspect the first split and the rank data before looking for an algorithm bug.

The planned route measures the Python binding through a usable result, including conversion. A direct Rust measurement would answer a different question and needs its own provenance.

### Hugging Face Tokenizers · a source of implementation ideas

**Hugging Face and contributors · Rust core · `hf-tokenizers`**

The [v1 engineering report](https://huggingface.co/blog/tokenizers-v1-release) describes a hybrid merge engine, a compact table for common pairs and reusable temporary storage. The design gives us specific hypotheses to test inside Burr. Short pieces may finish sooner with a small scan than with a priority queue. A table can replace frequent hash lookups at the cost of extra memory.

Hugging Face reports a 24-byte crossover and a 512-by-512 table. These are properties of that implementation. Java object layout, indexing and the local piece distribution determine where the trade-off falls for Burr. Preserve the external IDs even if internal symbols are renumbered.

### Gigatoken · the bulk-processing specialist

**Marcel Rød and contributors · Rust with Python interfaces · `gigatoken`**

[Gigatoken](https://github.com/marcelroed/gigatoken#benchmarks) specializes text splitting, caches the encoding of repeated pieces and reduces coordination between workers. The project exposes a file-oriented interface and compatibility interfaces. The latter can have different costs.

Its M4 Max table reports 7.60 GB/s for the grouped Llama 3/3.1/3.2 entry. The accompanying method describes an 11.9 GB file for Gigatoken, a 100 MB subset for Hugging Face and a 1 GB subset for tiktoken where supported. Splitting also differs. **Treat the reported rate as an external observation.** E3 must give all participants the same documents and require the same ordered output. A large file can reward parallelism and repeated pieces that rarely occur in a short interaction.

## Six experiments inside Burr

### Reusing a conversation · E1

Suppose the old input ends in `ab`. In a toy vocabulary, the only merges are `b + c → bc` followed by `a + bc → abc`. The old input takes two tokens. Appending one byte changes the result to one token. Blindly retaining all old IDs would be wrong.

| Local prototype | How it works | What might erase the gain |
| --- | --- | --- |
| `burr-restart` | Reuse IDs before a boundary known to remain valid under the complete profile. Encode the remainder. | Locating the common prefix, early edits or copying the old IDs |
| `burr-widen` | Start near the edit, verify a valid splice, widen the region when necessary and fall back to full encoding. | Repeated attempts on long unbroken text or a late full fallback |

P04 and P05 address the BPE algorithm as bytes arrive. P06 and P07 address reuse across requests. Their distinction matters when a renderer rewrites an ending or a control changes without a text change. Both variants are Burr experiments. Credit TokTier and Delta Tokenizer for the ideas. Keep upstream measurements separate.

The published numbers illustrate why the distinction matters. [Jiang and Gong, Table 1](https://arxiv.org/html/2605.30813v1) report 0.99× for English on their Llama 3.1 setup, which used a transformed dictionary. [Zhang and Cao](https://arxiv.org/abs/2610.19801) report roughly 40× for a returning turn against their Hugging Face reference. The first experiment processes a full input. The second can reuse most of the previous input. Those ratios answer different questions and neither predicts a Burr result.

Even when the returned IDs are exact, the effect on generation remains an open question. EI still decides whether the corresponding key/value cache pages can be reused. Until that integration is measured, report CPU time saved per turn and reserve first-token latency claims for EI.

### Reducing full-encoding work · E2

| Local prototype | Hypothesis | Most revealing comparison |
| --- | --- | --- |
| `burr-whole-piece` | A legal direct hit avoids merging. | Known pieces and near misses, with existing shortcuts identified |
| `burr-short-scan` | Scanning short pieces costs less than maintaining a heap. | Length buckets near the crossover, including tied and overlapping pairs |
| `burr-pair-table` | Frequent symbol pairs justify direct indexing. | Hits, misses and memory footprint on prose, identifiers and mixed scripts |
| `burr-ascii` | A specialized splitter reduces per-character work. | ASCII, accented French, mixed scripts and byte boundaries with identical splits |

A direct lookup in a static vocabulary and a cache of text supplied by users have different privacy implications. Keep any prompt-derived state bounded and isolated to the permitted session. No E2 result depends on sharing user data across requests.

## Changing what the model reads · E4 and E5

### Ordinary byte BPE and SuperBPE

The two local fits, `bpe-local` and `superbpe-local`, answer the question that matters for a future NNJava checkpoint. Does learning units across whitespace reduce the number of positions required for the same material? Ordinary BPE supplies a matched control. SuperBPE first learns subwords and later permits merges across spaces. A recurring phrase such as “as a result” could then become one unit if the training data justify it. See P01 and P08–P10.

**Illustrative counts only.** Suppose frozen Llama uses 1,000 IDs for a set of documents, local ordinary BPE uses 900 and SuperBPE uses 882. SuperBPE saves 11.8% against frozen Llama and 2% against the matched control. The smaller number is the evidence for the training-method change. The rest could reflect vocabulary budget, corpus fit or other differences from Llama.

Use identical training bytes, ordering, control and vocabulary budgets for the two fits. Freeze the transition choice before holdout. Require exact byte recovery and report English, French, code, structured data and mixed scripts separately. A smaller count gives a reason to investigate model training. It cannot establish downstream quality or authorize substituting new IDs into Llama’s existing weights.

### Byte Latent Transformer

The deferred entry `blt-deferred` is an architecture study. BLT groups bytes into variable-length patches and learns to encode and decode them around a larger model. It changes the unit of computation and the model itself. A future NNJava study would compare quality, compute, memory, bits per byte and time for equivalent tasks. See P11.

## What would change the engineering plan?

| Observation | Consequence |
| --- | --- |
| JTokkit leads on plain text but cannot express a required control | Study its ordinary-text path. Keep the full-profile comparison open. |
| Full encoders are close, while restart wins most returning turns | Prioritize session reuse and measure EI’s end-to-end benefit once prefix caching is available. |
| Gigatoken wins at many workers and ties at one | Investigate batching and scheduling in NNJava. Leave single-request conclusions separate. |
| SuperBPE wins only against frozen Llama | Investigate corpus fit and vocabulary training before attributing savings to cross-space merges. |
| A candidate wins only on repeated prompts or in one process | Report that condition and seek independent confirmation before changing Burr. |

The Halo Gemma 4 example motivated this work. GitHub BPE and Fast WordPiece offer further algorithmic context. None is a commissioned timing candidate. The [source register](Burr-Tokenizer-References.md) records their roles. Existing qualification gates, benchmark rules and release decisions remain unchanged.
