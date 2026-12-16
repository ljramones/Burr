# Burr tokenization prior art

**Engineering research · 16 December 2026 · Research note 01**

## 1. What is worth trying first?

> After EI 5x, measure how often a chat turn can reuse a verified token prefix. The most promising saving is avoiding a second pass over an unchanged conversation. Keep the Burr 0.1.0 release and its reference evidence untouched.

Two research results initially look contradictory. They measure different work.

| Research question | Reported result | Implication for Burr |
| --- | --- | --- |
| Can a new byte-pair encoding (BPE) algorithm process one complete input faster? | Jiang and Gong report 0.99× for English, 1.03× for Chinese and 1.02× for code on their Llama 3.1 setup. | Profile the whole input pipeline before considering a new merge engine. |
| Can a service avoid encoding previous turns again? | Zhang and Cao report about 40× faster turn tokenization versus their Hugging Face reference, and 59% lower median time to first token in a 100K-token SGLang chat test. | Test this separately at 4K and 32K once EI can reuse the model's prefix state. |

The first result is from [Incremental BPE Tokenization, Table 1](https://arxiv.org/html/2605.30813v1). The authors transformed the Llama dictionary for their algorithm. Their largest result, 3.13×, was on CodeLlama in English. The second is from the [Delta Tokenizer preprint](https://arxiv.org/abs/2610.19801). Neither study timed Burr, Java 25 or the EI workload.

### What this adds to the existing plan

- **T6** already requires safe restart. Measure how many bytes each fallback costs, especially on the longest turns.
- **T7** already covers buffers, memoization and SIMD. Check for an existing whole-piece lookup, then test a short-piece merge loop and compact pair tables if merging is still expensive.
- **NNJava** has a separate opportunity. A learned vocabulary can reduce the number of tokens the model processes. It needs a new model experiment.

Scope is technical literature and public implementations. This note proposes no release gate, production change or patent-clearance opinion.

## 2. Three meanings of incremental

| Operation | What changes | Prior art |
| --- | --- | --- |
| Output decoding | The engine commits another ID. The decoder may have to wait for the rest of a UTF-8 character. | Already part of Burr T2. No prompt history needs to be encoded here. |
| BPE on a growing byte string | A new byte may change the final tokenization of an earlier prefix. | [GitHub's BPE library](https://github.com/github/rust-gems/blob/main/crates/bpe/README.md) and [Jiang and Gong, ICML 2026](https://proceedings.mlr.press/v306/jiang26l.html) maintain prefix information incrementally. |
| Encoding another conversation turn | The new rendered prompt may append text, change an ending or edit history. | [TokTier](https://arxiv.org/abs/2607.29678) and [Delta Tokenizer](https://arxiv.org/abs/2610.19801) reuse prior work across requests. Treat these as related work from the same research effort. |

### Where the proof ends

Jiang and Gong give a worst-case cost proportional to the square of the logarithm of maximum token length per input byte for their BPE algorithm. [Mamouras and colleagues, PLDI 2026](https://pldi26.sigplan.org/details/pldi-2026-papers/87/An-Efficient-Algorithm-for-Streaming-BPE-Tokenization) derive a streaming delay bound for a BPE rule set. Both are worth revisiting for unusually long, unsplit pieces.

Neither bound alone settles where a complete Llama prompt can be cut. [Meta's Llama tokenizer](https://github.com/meta-llama/llama-models/blob/main/models/llama3/tokenizer.py) applies rules for contractions, numbers, letters, punctuation and whitespace before BPE. Control recognition and any normalization also affect boundaries. The pinned Burr profile and EI reference decide the required behaviour.

### A three-byte regression case

Assume one ordinary piece and two allowed merges. First combine `b` and `c` into `bc`, then `a` and `bc` into `abc`. Encoding `ab` gives two IDs. Appending `c` makes `abc` one ID. A prefix can exceed a one-token budget and later fit. This toy example illustrates [GitHub's observation](https://github.blog/ai-and-ml/llms/so-many-tokens-so-little-time-introducing-a-faster-more-flexible-byte-pair-tokenizer/) that counts can decrease on append.

For Barista context checks, trust EI's final count. Early rejection requires a proven lower bound from irrevocable tokens. A count of the unfinished input can be misleading.

## 3. T6 experiment for a returning conversation

### Start at the last demonstrably stable boundary

1. EI prepares the exact new prompt and identifies authorized controls. Compare it with a prior input from the same allowed session. Match the definition, options and rendering assumptions. Only an actual common prefix is eligible.
2. Start with the simplest case. If a previously recorded boundary is independent of later text under every applicable rule, reuse the preceding IDs and encode the remaining text with the correct positions and insertion policy.
3. For a later comparison, try the [TokTier approach](https://arxiv.org/abs/2607.29678). Re-encode a tail together with the append. Widen the search if necessary. Require a profile-specific stable split and matching ID and position evidence. Coincidental matching tokens or a fixed overlap alone cannot certify a cut.
4. If the proof fails or the input is outside the supported case, use full encoding. EI then compares the resulting IDs with the actual key/value (KV) cache and applies its own position, execution, isolation and page constraints.

### Why a fallback percentage can mislead

Consider 64 requests, each adding 2 KiB. The final prompt is 128 KiB. For illustration, assume a successful repair rereads 256 bytes of old text. The first request always uses full encoding.

| Strategy | Total input to encoding | Full / actual bytes |
| --- | --- | --- |
| Encode every request fully | 4,160 KiB | 1.00× |
| Repair every later turn | 143.75 KiB | 28.94× |
| Fully encode turns 61–64 too | 634.75 KiB | 6.55× |

The full case sums 2 KiB times the integers 1 through 64. The ideal repair case adds 63 tails of 0.25 KiB to 128 KiB. The last row substitutes four complete inputs, assuming direct fallback. Failed repair attempts would add more work.

These ratios describe bytes presented to the encoder. They exclude rendering, prefix comparison, retries, ID copying, prefill and scheduling. The 256-byte example supplies no correctness guarantee. Count every reread and report both fallback frequency and bytes by turn length.

## 4. T7 experiments for a single CPU request

Hugging Face published its [Tokenizers 1.0 engineering write-up](https://huggingface.co/blog/tokenizers-v1-release) on 16 December 2026. Its most useful contribution to Burr is a list of ways to avoid unnecessary merge work. Evaluate them separately after the T6 measurements.

| Candidate | Why it could help | Constraint for Burr |
| --- | --- | --- |
| Recognize a complete piece | A vocabulary entry whose bytes encode to that one ID can bypass the merge loop. A static table can be built using public vocabulary data alone. | First check the pinned profile's direct-match semantics. Compare exact bytes and lengths. Exclude unauthorized controls. |
| Use two merge strategies | The Hugging Face implementation uses a simple rescan through 24 bytes, then a priority queue. Short pieces can cost more to queue than to rescan. | Determine the crossover on Java 25. Preserve tie order and compare repeated and overlapping pairs. Keep a bounded strategy for very long inputs. |
| Compact common pairs | A dense index for the most frequent symbol pairs can avoid hashing. Hugging Face uses 512 symbols per axis. | Measure hit rate, memory, construction time and throughput. Internal indices must map back to the same external IDs and ranks. |
| Specialize the splitter | A fixed grammar permits an ASCII classifier and vector operations. Exact character data can handle non-ASCII cases. | Verify split boundaries before comparing IDs. Exercise mixed scripts, contractions, line endings and vector boundaries. |

### Check whether the shortcut already exists

The upstream [llama.cpp vocabulary implementation](https://github.com/ggml-org/llama.cpp/blob/master/src/llama-vocab.cpp) sets `ignore_merges` on its Llama 3 path and checks whole pieces against the vocabulary. Inspect the exact pinned revision and Burr source before scheduling this work. A second table may duplicate an existing shortcut.

A definition-only table contains no user text. A cache filled from prompts does. Try the former first when the profile permits it. For the latter, confine state to the permitted session, retain exact keys, bound memory and clear it on release. Thread-local storage alone does not isolate different users of the same worker.

## 5. Two ways to win a misleading benchmark

### Corpus throughput versus one request

[Gigatoken](https://github.com/marcelroed/gigatoken#benchmarks) reports 7.60 GB/s for the Llama 3 / 3.1 / 3.2 family on a 16-core M4 Max and an 11.9 GB OpenWebText file. The hardware makes this a useful comparator for NNJava. The workload includes file-oriented processing and parallelism. It cannot predict the latency of a single Burr call on a rendered conversation.

The [Halo Gemma 4 write-up](https://huggingface.co/spaces/plotarmordev/halo-gemma4-tokenization) prompted the investigation. I could not retrieve its primary benchmark here. Its reported 342.2× is excluded from estimates. A comparison would need to account for differences in the tokenizer, baseline, processor instructions and worker count.

| Intended decision | Compare like with like |
| --- | --- |
| Burr on one request | Same bytes, tokenizer definition, options, output ownership and concurrency. Measure warm CPU latency, startup and allocations separately. |
| NNJava corpus preparation | Same documents, separators, ordering, worker budget and output format. Report input bytes/s, IDs/s, peak memory and time until batches are usable. |
| Barista under load | Mix returning sessions with fresh long prompts. Observe queue delay and time to first token at median and p95. Compare tail latency only with sufficient samples. |

### When identical text means different IDs

[Same Bytes, Different Authority](https://arxiv.org/abs/2609.35932) studies the effect of representing the same visible marker as a reserved ID or as ordinary text. The authors report model-dependent effects. Preserving the distinction is a useful correctness check even without undertaking prompt-injection detection.

Create two fixtures with identical visible bytes and different caller-authorized control spans. Check expected IDs and positions separately, then repeat in both cache orders. A rendered-text-only key can confuse them. EI owns the authorized spans. Burr must respect them. Run the same test after editing only the origin of the marker, keeping the visible bytes unchanged. Cupping's static inspection does not establish what EI actually executed.

## 6. NNJava can change the unit of work

> A faster encoder shortens CPU preparation. A tokenizer that represents the same document with fewer IDs can also reduce the number of positions a newly trained model must process. These have different costs and evidence requirements.

### A controlled training comparison

[SuperBPE](https://arxiv.org/abs/2503.13423) first learns subwords and later allows merges across spaces. Liu and colleagues report up to 33% fewer tokens at a 200,000-entry vocabulary in their evaluation. Their model comparisons involved pretraining from scratch. This result gives no basis for replacing the vocabulary of EI's qualified Llama checkpoint.

[Faster Superword Tokenization, COLM 2026](https://proceedings.colm.cc/paper_files/paper/2026/hash/9976bbdaeac9c2ffc9882a88af191098-Abstract-Conference.html) describes aggregating candidate sequences by frequency during vocabulary learning. That could make a small comparison economical before committing model-training compute.

| Step | Decision |
| --- | --- |
| Screen on held-out documents | Train ordinary BPE and a superword alternative on identical training bytes with equal vocabulary budgets and reserved controls. Measure bytes per token and sequence length by language and domain. |
| Check for side effects | Compare code, French, English, mixed scripts, JSON and rare strings. Check document boundaries, target spans and changes to prompt endings. A cross-space merge can invalidate old restart assumptions. |
| Decide whether to train | If compression merits the experiment, compare small models at matched compute. Record data exposure, held-out bits per byte, task quality and wall time per equivalent workload. Include a matched-data comparison if practical. |

[Wei and colleagues](https://aclanthology.org/2026.emnlp-main.1783/) found that compression balance and best downstream reasoning performance did not select the same approach across their multilingual evaluation. Keep both measures.

For a more radical branch, [Byte Latent Transformer](https://arxiv.org/abs/2412.09871) groups bytes into variable-sized patches based on predictability. That is an NNJava architecture study requiring different model machinery. Keep it independent of Burr's runtime contract.

## 7. How to decide on the M4 Max

**Leave the 0.1.0 qualification run intact.** Preserve the T0.4 old-EI and Burr measurements with their original protocol and hashes. Record the relevant commits, model, options and original prompt bytes for later comparisons. Run the following experiments only when their consumer is ready.

### Three controlled comparisons

| Study | Alternatives and primary question |
| --- | --- |
| EI Phase 7 and Burr T6 | Full encoding versus restart at a proven split versus a widening search with full fallback. Hold the initial KV state constant within each pair. Does a returning user see the first token sooner? |
| EI Phase 7b and Burr T7 | Compare the best qualified path with one CPU change at a time. Which component still consumes enough time to affect the request? |
| NNJava after T4 | Separate calls versus ordered document batches, then controlled worker scaling. Does the training loop spend less time waiting for data? |

Run matched 4K and 32K histories. Include a fresh prompt, ordinary appends, edits earlier in the transcript, a rewritten template ending, long digit and whitespace runs, mixed scripts and cold sessions. Force every optimized path and every fallback. Retain actual processed bytes, fallback reason, retained memory and the first mismatched ID if any.

### Count the cost that remains

A Java `int[]` holding 32,768 IDs has 128 KiB of payload. A new contiguous result can still require a full-prefix copy after a tiny edit. Measure rendering, comparison, encoding, copying, KV matching, prefill and end-to-end latency separately. Consider sharing immutable ID ranges only if measured copying warrants an API change.

If encoding accounts for 2% of initial latency, even making it instantaneous can save at most 2% with everything else fixed. Recompute the share on cache hits. Do not assume the same fraction survives prefix caching.

**Keep a change only when** all ordered IDs and control decisions match, the target benefit exceeds the observed run-to-run variation, memory stays bounded and the existing engine contract holds. Report the four EI capture results when qualifying an engine change. No threshold in this note overrides the registered gates.

## 8. Reference implementations and limits

### What to inspect when the work resumes

| Source | Best use | Limitation |
| --- | --- | --- |
| [JTokkit](https://github.com/knuddelsgmbh/jtokkit) | Compare Java registry design, shareable encoders and custom encodings. | Compare speeds only if the exact rules and options match. A similar vocabulary size is insufficient. |
| [GitHub BPE](https://github.com/github/rust-gems/blob/main/crates/bpe/README.md) | Study appends, counting and alternative BPE algorithms. | Its greedy and minimum-token strategies can change IDs. Exclude them from EI's exact path. |
| [TokTier](https://github.com/asu-idi/toktier) | Examine session reuse, fallback and testing against ordinary full encoding. | Verify the profile assumptions before adapting any rule to GGUF. |
| [vLLM proposal](https://github.com/vllm-project/vllm/issues/47582) | Review how incremental encoding interacts with formatting, truncation and cache keys. | An issue describes a proposal. It is insufficient evidence of shipped behaviour. |
| [Hugging Face v1](https://huggingface.co/blog/tokenizers-v1-release) | Study the two merge paths, compact pair tables, Unicode data and whole-piece checks. | The authors disclose some changed IDs across their broad survey. Burr needs zero differences for its pinned scope. |
| [Fast WordPiece](https://aclanthology.org/2021.emnlp-main.160/) | Study trie transitions and single-pass segmentation if T5 gains a real WordPiece consumer. | A different segmentation algorithm requires separate fixtures and qualification. |

### Evidence boundaries

This review combines published papers, preprints, project reports and the supplied Burr plans. External measurements remain the authors' results. Repository links can move. Record an exact revision and check applicable notices before any implementation study.

I could not verify the local Burr candidate `dd58e78` or the precise llama.cpp build used by the local conformance suite. Confirm existing fast paths against those sources first. No benchmark was run for this review and no repository, release decision or roadmap was changed.
