# Burr · Papers and implementation sources

**Research bibliography · 16 December 2026**

Companion to [Which tokenizer belongs in which comparison?](Burr-Tokenizer-Comparison.md). The [BibTeX file](Burr-Tokenizer-References.bib) contains the same 14 works with the citation keys shown below.

The list brings together the papers used in the prior-art note, provenance inventory and benchmarking addendum. P02 was added for the present comparison. For each work we checked the publication or preprint record and the relevant abstract, passage or table. Conference and preprint versions of the same paper count once. Where names differ across versions, the conference citation takes precedence. The long author list for P02 is abbreviated.

| Reading question | Start here |
| --- | --- |
| Why can two BPE implementations disagree on Llama IDs? | P01–P03 and the Meta, llama.cpp, JTokkit and tiktoken sources below |
| Can Burr safely avoid repeating work? | P04–P07 |
| Would a different vocabulary benefit NNJava? | P08–P10 |
| What would require a separate architecture or tokenizer profile? | P11–P12 |
| What makes a small speed difference credible? | M01–M02 |

## Vocabulary, model identity and controls

### P01 · [Neural Machine Translation of Rare Words with Subword Units](https://aclanthology.org/P16-1162/)

Rico Sennrich, Barry Haddow, Alexandra Birch. ACL 2016 · long paper. [DOI](https://doi.org/10.18653/v1/P16-1162) · `Sennrich2016Subword`

Provides the NLP background for learning subword units with byte pair encoding (BPE). E4 uses a locally fitted byte-level control whose alphabet, text rules and training corpus must be specified separately.

### P02 · [The Llama 3 Herd of Models](https://arxiv.org/abs/2407.21783v3)

Aaron Grattafiori, Abhimanyu Dubey, Abhinav Jauhri, et al. Meta · arXiv:2407.21783v3. `Grattafiori2024Llama3`

Explains the choice of a larger, multilingual vocabulary and its relationship to tiktoken. Added for this comparison note. The paper gives the design rationale. The approved artifact supplies the exact ID map. [Vocabulary discussion](https://arxiv.org/html/2407.21783v3).

### P03 · [Same Bytes, Different Authority: Reserved-Token Representations in Chat-Template Prompt Injection](https://arxiv.org/abs/2609.35932)

Yan Zhan, Yunze Song, Mengkai Hou, Wanting Zhang, Shaobo Liu, Zhijun Gao. Preprint · arXiv:2609.35932. `Zhan2026Authority`

Motivates testing a literal marker and an authorized control with identical visible text. E0–E3 compare the IDs at the intended positions. These fixtures test representation and cache isolation. They do not certify prompt-injection resistance.

## Incremental and streaming tokenization

### P04 · [Incremental BPE Tokenization](https://proceedings.mlr.press/v306/jiang26l.html)

Shenghu Jiang, Ruihao Gong. ICML 2026 · PMLR 306, pp. 52312–52342. `Jiang2026Incremental`

Maintains tokenizations as an input grows byte by byte. Table 1 reports quite different gains for CodeLlama and Llama 3.1 and flags a transformed Llama dictionary. E1 still needs a proof for the complete prompt pipeline. [Table 1 and Appendix A](https://arxiv.org/html/2605.30813v1).

### P05 · [An Efficient Algorithm for Streaming BPE Tokenization](https://pldi26.sigplan.org/details/pldi-2026-papers/87/An-Efficient-Algorithm-for-Streaming-BPE-Tokenization)

Konstantinos Mamouras, Angela W. Li, Yudi Yang. PLDI 2026 · research paper. [DOI](https://doi.org/10.1145/3808330) · `Mamouras2026Streaming`

Studies how long a streaming encoder must wait before it can commit output for a fixed BPE rule set. The proof concerns the merge rules. A Burr restart point also has to survive splitting, control recognition and changes to the rendered input.

### P06 · [TokTier: Exact Stateful CPU+GPU Tokenization for Agentic LLM Serving](https://arxiv.org/abs/2607.29678v3)

Zhenyu Zhang, Zhichao Cao. Preprint · arXiv:2607.29678v3. `Zhang2026TokTier`

Develops a stateful service that checks a splice boundary, widens the repair window or falls back. E1 borrows the repair question. Its GPU path is outside Burr’s CPU evaluation.

### P07 · [Delta Tokenizer: Reference-Identical Tokenization of Session Deltas and Segment-Parallelism for Long Prompts on Multicore CPUs](https://arxiv.org/abs/2610.19801)

Zhenyu Zhang, Zhichao Cao. Preprint · arXiv:2610.19801. `Zhang2026Delta`

Separates small updates to an existing session from parallel processing of a long fresh prompt. E1 measures the former. E3 parallelizes ordered documents and makes no claim to reproduce the latter. P06 and P07 come from the same authors and share ideas.

## Vocabulary training and model alternatives

### P08 · [SuperBPE: Space Travel for Language Models](https://proceedings.colm.cc/paper_files/paper/2025/hash/e3bf2f0f10774c474de22a12cb060e2c-Abstract-Conference.html)

Alisa Liu, Jonathan Hayase, Valentin Hofmann, Sewoong Oh, Noah A. Smith, Yejin Choi. COLM 2025 · conference paper. `Liu2025SuperBPE`

Learns subwords first and then allows units to span whitespace. The authors also train language models. E4 asks the narrower question of how many IDs the same held-out bytes require at a matched vocabulary budget. [Preprint](https://arxiv.org/abs/2503.13423).

### P09 · [Faster Superword Tokenization](https://proceedings.colm.cc/paper_files/paper/2026/hash/9976bbdaeac9c2ffc9882a88af191098-Abstract-Conference.html)

Craig Schmidt, Yuval Pinter, Chris Tanner. COLM 2026 · conference record. `Schmidt2026Faster`

Aggregates frequent sequences during vocabulary learning to reduce training cost. Relevant if E4 fitting is expensive. Record trainer speed independently from the speed of encoding with a finished vocabulary. The author order here follows the conference record. [Preprint with different author order](https://arxiv.org/abs/2604.05192).

### P10 · [Equity with Efficiency: An Empirical Study of Tokenizers for Multilingual Large Language Models](https://aclanthology.org/2026.emnlp-main.1783/)

Kieron Seven Lee Jun Wei, Muhammad Reza Qorib, Andrew Ivan Soegeng, Hwee Tou Ng. EMNLP 2026 · pp. 40622–40636. [DOI](https://doi.org/10.18653/2026.emnlp-main.1783) · `Wei2026Equity`

Studies differences across eleven Southeast Asian languages and compares tokenizer statistics with downstream model results. It motivates reporting each language and domain separately. Its language mix cannot predict Burr’s English, French or code results.

### P11 · [Byte Latent Transformer: Patches Scale Better Than Tokens](https://aclanthology.org/2025.acl-long.453/)

Artidoro Pagnoni, Ramakanth Pasunuru, Pedro Rodriguez, John Nguyen, Benjamin Muller, Margaret Li, Chunting Zhou, Lili Yu, Jason E Weston, Luke Zettlemoyer, Gargi Ghosh, Mike Lewis, Ari Holtzman, Srini Iyer. ACL 2025 · long paper, pp. 9238–9258. [DOI](https://doi.org/10.18653/v1/2025.acl-long.453) · `Pagnoni2025BLT`

Studies a model that groups raw bytes into variable-length patches and learns local encoding and decoding. E5 remains a possible NNJava architecture experiment. A patch count has no fixed exchange rate with Llama IDs. [Earlier preprint](https://arxiv.org/abs/2412.09871).

### P12 · [Fast WordPiece Tokenization](https://aclanthology.org/2021.emnlp-main.160/)

Xinying Song, Alex Salcianu, Yang Song, Dave Dopson, Denny Zhou. EMNLP 2021 · pp. 2089–2103. [DOI](https://doi.org/10.18653/v1/2021.emnlp-main.160) · `Song2021WordPiece`

Develops a linear-time algorithm for WordPiece’s longest-match segmentation. A useful reference if a future Burr consumer needs WordPiece. Substituting longest match for Llama’s ranked merges would change the question.

## Benchmark methodology

### M01 · [Rigorous Benchmarking in Reasonable Time](https://kar.kent.ac.uk/33611/45/p63-kaliber.pdf)

Tomas Kalibera, Richard Jones. ISMM 2013 · pp. 63–74. [DOI](https://doi.org/10.1145/2464157.2464160) · `Kalibera2013Benchmarking`

Distinguishes variance across operations, executions and builds. Addendum 02 keeps process identities so thousands of calls within one JVM cannot masquerade as thousands of independent trials.

### M02 · [Virtual Machine Warmup Blows Hot and Cold](https://arxiv.org/abs/1602.00602v6)

Edd Barrett, Carl Friedrich Bolz-Tereick, Rebecca Killick, Sarah Mount, Laurence Tratt. OOPSLA 2017 · Proceedings of the ACM on Programming Languages. [DOI](https://doi.org/10.1145/3133876) · `Barrett2017Warmup`

Examines whether virtual machines reliably reach a stable performance regime. Addendum 02 asks for time-ordered observations, warm-up diagnostics and fresh executions before relying on small JVM differences.

## Implementation sources and engineering notes

These links identify projects and interfaces. The local provenance records identify the versions, binaries, adapters and definitions actually measured. A link to a moving branch cannot establish a benchmark revision.

| Source | What it contributed |
| --- | --- |
| [Burr](https://github.com/ljramones/Burr) and [ExpressoInference](https://github.com/ljramones/ExpressoInference) | Project locations supplied by Larry. The Burr design, M4 evaluation, two addenda and 17-entry inventory define the local comparison. The local builds remain to be identified from run evidence. |
| [Meta Llama tokenizer](https://github.com/meta-llama/llama-models/blob/main/models/llama3/tokenizer.py) and [Llama 3.1 model card](https://huggingface.co/meta-llama/Llama-3.1-8B-Instruct) | Relationship between the model’s vocabulary and the tiktoken implementation. Verify version-specific controls independently. |
| [llama.cpp vocabulary source](https://github.com/ggml-org/llama.cpp/blob/master/src/llama-vocab.cpp) | Native reference behaviour and the conditional whole-piece lookup. Check the actual GGUF and pinned code path. |
| [JTokkit custom encodings](https://github.com/knuddelsgmbh/jtokkit), [usage guide](https://jtokkit.knuddels.de/docs/getting-started/usage) and [1.1.0 encoding API](https://javadoc.io/static/com.knuddels/jtokkit/1.1.0/com/knuddels/jtokkit/api/Encoding.html) | Java BPE registration, ordinary text and recognized special-token handling. This documentation version does not pin the local test. |
| [OpenAI tiktoken](https://github.com/openai/tiktoken) and [encoding API](https://github.com/openai/tiktoken/blob/main/tiktoken/core.py) | Custom rank maps, splitting expressions, control permissions and batch worker settings. |
| [Hugging Face Tokenizers](https://github.com/huggingface/tokenizers) and [v1 engineering article](https://huggingface.co/blog/tokenizers-v1-release) | Origin of the hybrid merge strategy, compact pair table, splitting and buffer-reuse ideas in E2. |
| [Gigatoken](https://github.com/marcelroed/gigatoken#benchmarks) | Throughput claims, input sizes, parallel splitting and different interfaces. The repository’s comparison conditions explain why E3 fixes a common workload. |
| [TokTier repository](https://github.com/asu-idi/toktier) and [vLLM discussion 47582](https://github.com/vllm-project/vllm/issues/47582) | Session-reuse context. The vLLM item is a proposal. Neither link establishes that an upstream implementation ran in E1. |
| [GitHub BPE](https://github.com/github/rust-gems/blob/main/crates/bpe/README.md) and [engineering article](https://github.blog/ai-and-ml/llms/so-many-tokens-so-little-time-introducing-a-faster-more-flexible-byte-pair-tokenizer/) | Prefix behaviour and alternate segmentation strategies. Context only. |
| [SuperBPE project](https://superbpe.github.io/) and [Meta BLT](https://github.com/facebookresearch/blt) | Research implementations for E4 and the deferred E5 question. Record the actual trainer independently. |
| [OpenJDK JMH example](https://github.com/openjdk/jmh/blob/master/jmh-samples/src/main/java/org/openjdk/jmh/samples/JMHSample_08_DeadCode.java) and [order-statistics lecture notes](https://kam.mff.cuni.cz/~tyomkyn/teaching/PS1_2026/PS1_Lecture12.pdf#page=3) | Support for consuming benchmark results and the optional median interval in Addendum 02. These are teaching resources. |

### Origin of the investigation

The [Halo Gemma 4 write-up](https://huggingface.co/spaces/plotarmordev/halo-gemma4-tokenization) prompted the initial question. The underlying benchmark could not be verified for this review. Its reported speedup is excluded from Burr estimates. The work targets another tokenizer and hardware configuration. It has no entry in the formal paper count or the M4 timing matrix.
