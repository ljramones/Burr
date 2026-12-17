# Burr

Burr is a standalone Java 25 library in development for encoding text into token IDs and decoding those IDs back into text. Its goal is for NNJava during training and ExpressoInference during inference to produce identical token IDs from the same prepared input, tokenizer definition, and encoding options.

## Build and verify

Run `./mvnw clean verify` with JDK 25 to build the runtime and run the JUnit 5 tests. Once Maven has cached the build dependencies, `./mvnw -o clean verify` repeats the build offline. The development build produces `target/burr-0.2.0-SNAPSHOT.jar`. Java sources use four spaces and tests use names such as `TokenizerTest.java` under `src/test/java/`. The build has no configured formatter.

The candidate accepts caller-supplied Llama 3.1 tokenizer data, encodes text, decodes bytes and streams committed IDs. The 0.1.0 release candidate is staged locally. See the [Java API and usage example](qualification/scalar/README.md), [implementation status](docs/implementation/STATUS.md), [release evidence](qualification/releases/0.1.0/README.md) and [portable conformance suite](qualification/conformance/README.md).


## Supported tokenizer families

Burr reads no model files itself. The caller passes the vocabulary, token types and merges from a GGUF file (or a
`tokenizer.json`), and Burr chooses its rules from the file's `tokenizer.ggml.pre` name. Every family below gives the same
IDs and text as llama.cpp b12977, the pinned reference, on 4,424 texts in several scripts, with special tokens parsed and
not parsed. A file naming any other family is refused by name, never tokenized by guesswork.

| Family (`tokenizer.ggml.pre`) | Checked with these model files | Encoder | Since |
|---|---|---|---|
| `llama-bpe` | Llama 3.1 8B Instruct, Llama 3.2 1B Instruct | Fast (scalar and vector), qualified | 0.1.0 |
| `smollm` | SmolLM2 135M | Fast (scalar) | 0.3.0 |
| `gpt-2` | GPT-2 (llama.cpp's test vocabulary) | Fast (scalar) | 0.3.0 |
| `qwen2` | Qwen3 0.6B | Reference | 0.3.0 |
| `gpt-4o` | gpt-oss 20B | Reference | 0.3.0 |

Llama 3.2 has exactly the Llama 3.1 tokenizer and gets the same identity, so 0.1.0 already serves it. The fast encoder
serves a family only when its own checks at preparation show that it cannot change an ID; other families use the
reference encoder, which is about a tenth as fast.

Some vocabularies, such as SmolLM2's, have no token for a few bytes. Text containing one is refused, so training data
never loses text unnoticed; `EncodeOptions.skipMissingBytes` drops such bytes instead, as llama.cpp does.

Planned: SentencePiece files (Gemma 3, Mistral, Llama 2) and Qwen3.5. See the [roadmap](docs/roadmap/Burr-Roadmap.md).
How each family was checked: [qualification/profiles](qualification/profiles/README.md).

## Java 25 performance

Burr targets competitive CPU tokenization with exact ordered IDs. Use primitive storage and bounded worker-owned scratch in hot paths. Keep a portable scalar path and isolate optional Vector API kernels. Verify the same inputs on both paths, including mixed Unicode, control policy changes and short tails. Record allocations, retained memory and which path actually ran. Require independent confirmation of workload benefits before adoption.

The [Java 25 comparison](docs/evaluation/Burr-M4-Benchmark-Process.md#java-25-comparison) evaluates the qualified reference, optimized scalar and vectorized encoders in `bench/evaluation/java25/`. Follow the shared host procedure for all evaluation work.

`Tokenizer.encode` uses the packed encoder by default. Its [research note](docs/research/Burr-Packed-Encoder.md) describes the design and measurements. See [choosing an encoder](qualification/scalar/README.md#choosing-an-encoder) for repeated and bulk work.

## Project concept

Read the [current concept](docs/concept/Burr-Concept.md) or the [original draft 0.1 PDF](docs/concept/Burr-Concept.pdf).

## Project design

The design proposal (0.1, 16 December 2026) describes Burr’s architecture, its encoding and decoding contracts, and how ExpressoInference would adopt it as the first consumer. Read it in [Markdown](docs/design/Burr-Design.md) or [PDF](docs/design/Burr-Design.pdf).

## Project roadmap

The roadmap (proposal 0.1, 16 December 2026) sets out the milestones for releasing Burr and the checks ExpressoInference must pass before entering phase 5b-1. Read the [current roadmap](docs/roadmap/Burr-Roadmap.md), the [original proposal PDF](docs/roadmap/Burr-Roadmap.pdf), or the [EI Phase 5x handoff](docs/roadmap/EI-5x-handoff.md).
