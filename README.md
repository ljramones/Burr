# BurrToken

BurrToken is a standalone Java 25 tokenizer for training and inference. It gives NNJava and ExpressoInference a common tokenization contract. Version 0.2.0 supports Llama 3.1 and 3.2. Its scalar and Vector API paths reproduce the pinned llama.cpp token IDs on the published conformance cases.

BurrToken was called Burr until 18 December 2026. The 0.2.0 tokenizer is the `gpt2` model with the `llama-bpe` pre-tokenizer. More tokenizer families are planned for 0.3.0. The runtime jar is about 67 KB and needs nothing outside the JDK. Which consumers use which version, and how far each has been checked, is in [release and consumer status](#release-and-consumer-status).

## How BurrToken works

### What tokenization is

Language models never see letters. They read a list of whole numbers, each standing for a piece of text called a
*token*. Every model has a fixed vocabulary of these pieces: 128,256 for Llama 3, 49,152 for SmolLM2. Common words are
one piece, rarer words are built from a few, and in most vocabularies every single byte is a piece too, so any text
at all can be written. *Tokenizing* turns text into those numbers, and *decoding* turns the numbers a model writes back into text.

Here is one sentence as two models see it. A `␣` marks a space, which belongs to the word after it.

| Model | Tokens for `Tokenizers turn text into numbers, 12345 at a time.` | Count |
|---|---|---:|
| Llama 3 | `Token` `izers` `␣turn` `␣text` `␣into` `␣numbers` `,` `␣` `123` `45` `␣at` `␣a` `␣time` `.` | 14 |
| SmolLM2 | `Token` `izers` `␣turn` `␣text` `␣into` `␣numbers` `,` `␣` `1` `2` `3` `4` `5` `␣at` `␣a` `␣time` `.` | 17 |

The pieces differ, and so do the numbers: `␣text` is 1495 for Llama 3 and 1694 for SmolLM2. BurrToken 0.2.0 supports
the Llama 3.1 and 3.2 tokenizer; SmolLM2, GPT-2, Qwen3 and gpt-oss are in development for 0.3.0.

### Why it has to be exact

A model learns from the numbers, not from the text. If a tokenizer cut `12345` into `123` `45` for a model trained on
`1` `2` `3` `4` `5`, the model would receive a pattern it has never seen. Its answers would get worse with no error
anywhere. A tokenizer is therefore either exactly right, number for number, or wrong. It also sets cost and speed:
prompts, context windows and training budgets are all counted in tokens, and every word of a training corpus passes
through the tokenizer before the model sees it.

### How it is done

```mermaid
flowchart LR
    text["Text"] --> special["1 · Take out special markers,<br/>such as end of turn"]
    special --> split["2 · Split into words<br/>by the model family's rules"]
    split --> known{"3 · Is the word<br/>in the vocabulary?"}
    known -- yes --> ids["Token IDs"]
    known -- no --> merge["4 · Start from single bytes and<br/>join the best-ranked pair,<br/>again and again"]
    merge --> ids
    ids --> model["Language model"]
    model -- "the IDs it writes" --> decode["5 · Decode<br/>IDs to bytes to text"]
```

1. **Special markers** such as the end of a chat turn have their own numbers. They are found first, when the caller asks.
2. **Splitting** follows rules that differ between model families: where letters end, how many digits stay together,
   and where spaces and punctuation go. Llama 3 keeps up to three digits together; SmolLM2 cuts every digit apart.
3. **Looking up**: a word that is itself in the vocabulary becomes its number.
4. **Merging**: any other word starts as single bytes. The model's ranked list of merges, learned from its training
   text, joins the best-ranked neighbouring pair again and again until nothing more joins. This method is byte-pair
   encoding (BPE), used by Llama, Qwen, GPT-2, gpt-oss and many others.
5. **Decoding** turns each number back into its bytes and joins them into text, also piece by piece as a model writes.

### What is different about BurrToken

```mermaid
flowchart TB
    file["Model file<br/>vocabulary and merges"] --> prepare["Prepare: check it is the Llama 3 tokenizer,<br/>compute the fingerprint"]
    prepare --> fast["Fast encoder<br/>whole words first, remembers recent words,<br/>merges words side by side"]
    prepare --> reference["Reference encoder<br/>step by step, as llama.cpp does"]
    fast -. "checked against" .-> reference
    fast --> same["The same IDs as llama.cpp"]
```

- **Exact, and checked.** The Llama 3 tokenizer is compared with llama.cpp, the open-source engine many people use to
  run models on their own machines, number for number. A portable conformance suite of 665 cases in many scripts, with
  every option, ships with each release so that any other implementation can be checked the same way.
- **Refuses rather than guesses.** An unknown tokenizer, a changed definition or broken text stops with an error that
  says where, never with quietly changed numbers.
- **A fingerprint for every tokenizer.** Each prepared tokenizer has an identity computed from its rules, vocabulary and
  settings. The trainer (NNJava) and the inference engine (ExpressoInference) compare it before they exchange a single
  number.
- **Two encoders, one answer.** A plain reference encoder works step by step, as llama.cpp does. The fast encoder
  looks up whole words before merging, can remember words it has seen and merges several words side by side. It
  classifies text 64 bytes at a time with bit operations and Java's Vector API, and without the Vector API it uses a
  scalar path. Both paths give exactly the reference's IDs. In the qualified benchmark it was 17.6 to 21.9 times faster
  than Burr 0.1.0's step-by-step encoder.
- **Small and self-contained.** One jar of about 67 KB, pure Java 25, no native code and no other libraries. The
  vocabulary comes from the model file the caller already has; BurrToken never ships one.
- **Private by default.** A plain call forgets the text when it returns. An encoder that remembers words to save time
  belongs to one caller, and a shared word table is meant for one trusted job, such as a training run, never for
  different users.

The fast encoder builds on ideas published by Gigatoken (Marcel Rød), Hugging Face Tokenizers and tuetoken
(Vadim Borisov); the code is BurrToken's own. See [the packed encoder notes](docs/research/Burr-Packed-Encoder.md#credit) and
the [prior-art survey](docs/research/Burr-Tokenization-Prior-Art.md).

## Install

BurrToken is published as [GitHub releases](https://github.com/ljramones/BurrToken/releases), not on Maven Central. Download `burrtoken-0.2.0-maven.zip` and `SHA256SUMS` from the [v0.2.0 release](https://github.com/ljramones/BurrToken/releases/tag/v0.2.0), then install it into your local Maven repository:

```sh
shasum -a 256 -c SHA256SUMS --ignore-missing
unzip burrtoken-0.2.0-maven.zip
cd burrtoken-0.2.0/repository/org/dynamisengine/burrtoken/0.2.0
mvn install:install-file -Dfile=burrtoken-0.2.0.jar -DpomFile=burrtoken-0.2.0.pom
```

```xml
<dependency>
    <groupId>org.dynamisengine</groupId>
    <artifactId>burrtoken</artifactId>
    <version>0.2.0</version>
</dependency>
```

The Java package and module name are still `org.dynamisengine.burr`. Code written for Burr 0.1.0 (`org.dynamisengine:burr:0.1.0`) compiles unchanged: 0.2.0 only adds to the API. Run with `--add-modules jdk.incubator.vector` to use the Vector API path; without it, BurrToken uses its scalar path and returns the same IDs.

## Build and verify

Run `./mvnw clean verify` with JDK 25 to build the runtime and run the JUnit 5 tests. Once Maven has cached the build dependencies, `./mvnw -o clean verify` repeats the build offline. The build produces `target/burrtoken-0.2.0.jar`. Java sources use four spaces and tests use names such as `TokenizerTest.java` under `src/test/java/`. The build has no configured formatter.

The application supplies the Llama 3.1 tokenizer data (vocabulary and merges from the model's GGUF file). BurrToken encodes text, decodes bytes and streams committed IDs. See the [Java API and usage example](qualification/scalar/README.md), [implementation status](docs/implementation/STATUS.md), [0.2.0 release evidence](qualification/releases/0.2.0/README.md), [0.1.0 release evidence](qualification/releases/0.1.0/README.md) and [portable conformance suite](qualification/conformance/README.md).

## Release and consumer status

**18 December 2026.** Publishing a release, verifying its download, testing a consumer's adapter and the consumer accepting it are separate steps. This table shows which have happened.

| Version | Published | Download verified | Consumer adapter tests | Consumer acceptance |
| --- | --- | --- | --- | --- |
| Burr 0.1.0 | Yes, 18 December ([v0.1.0](https://github.com/ljramones/BurrToken/releases/tag/v0.1.0)) | Yes, byte-identical to the qualified staging | ExpressoInference: Gates A–E passed on the staged bytes, 16 December, including all four live captures | EI 0.4.0 approved it on conditions, two of which are not yet recorded as met. EI 0.4.0 is not yet published |
| BurrToken 0.2.0 | Yes, 18 December ([v0.2.0](https://github.com/ljramones/BurrToken/releases/tag/v0.2.0)) | Yes, and installed into an empty Maven repository | None yet | None yet. EI plans to move from 0.1.0 when its Phase 5 opens |

NNJava does not use BurrToken yet. Its adoption (roadmap T4) needs a named training workload and has not been qualified. Details: [implementation status](docs/implementation/STATUS.md).

## Speed

`Tokenizer.encode` uses the packed encoder by default and forgets everything when it returns. `newEncoder()` gives an encoder that remembers the words it has seen until `clear()`, which pays off when the same text comes back, as with a chat prompt that grows each turn. Keep one per session. `newEncoder(WordTable)` shares remembered words between encoders within one trusted job, such as preparing a training corpus; never share one between users. See [choosing an encoder](qualification/scalar/README.md#choosing-an-encoder). The [research note](docs/research/Burr-Packed-Encoder.md) explains how the encoder works and credits the projects whose ideas it uses.

Scored benchmark of the released classes, night of 17 December 2026, Apple M4 Max, one thread. These results are for a repeated prompt: each prompt of 4,096 or 32,768 tokens was encoded again and again. The shared word table was not part of this run. Times are per encode; noise between identical builds was 0.5% at 4K and 0.7% at 32K, and every result below is clear of it.

| Encoder | 4K prompt | 32K prompt |
|---|---:|---:|
| llama.cpp | 497 µs | 4.77 ms |
| Burr 0.1.0 | 699 µs | 5.11 ms |
| BurrToken 0.2.0, scalar path | 44 µs | 269 µs |
| **BurrToken 0.2.0** (`encode`, Vector API) | **40 µs** | **232 µs** |
| Hugging Face Tokenizers | 39 µs | 343 µs |
| **BurrToken 0.2.0, remembering** (`newEncoder`) | **14 µs** | **121 µs** |
| Gigatoken | 13 µs | 100 µs |
| tuetoken | 11 µs | 82 µs |

BurrToken's default encoder is 12.5 times faster than llama.cpp at 4K and 20.6 times at 32K, and 17.6 and 21.9 times faster than Burr 0.1.0. Remembering words, it is 2.7 to 2.8 times faster than Hugging Face Tokenizers, which also remembers words. Gigatoken and tuetoken, which remember words too, are still faster: BurrToken takes 13 to 20% longer than Gigatoken and 36 to 46% longer than tuetoken. All of these returned exactly the same IDs.

Encoding new text that the encoder has not seen is the harder test. On 17 December, macOS background work interrupted that half of the benchmark, so it has not yet been measured for this release. A rerun is scheduled, and its results will be added once they are scored. The development trials in the [research note](docs/research/Burr-Packed-Encoder.md) are not scored results.

[Benchmark method](docs/evaluation/Burr-M4-Benchmark-Process.md)

## Project concept

Read the [current concept](docs/concept/Burr-Concept.md) or the [original draft 0.1 PDF](docs/concept/Burr-Concept.pdf).

## Project design

The design proposal (0.1, 16 December 2026) describes Burr’s architecture, its encoding and decoding contracts, and how ExpressoInference would adopt it as the first consumer. Read it in [Markdown](docs/design/Burr-Design.md) or [PDF](docs/design/Burr-Design.pdf).

## Project roadmap

The [current roadmap](docs/roadmap/BurrToken-Roadmap.md) (18 December 2026) shows each stage's owner, dependencies, status and evidence, and adds T8, native compilation. The [16 December proposal](docs/roadmap/Burr-Roadmap.md) ([PDF](docs/roadmap/Burr-Roadmap.pdf)) is the historical baseline. It holds the detailed criteria for T0–T7 and the checks ExpressoInference must pass before phase 5b-1. See also the [EI Phase 5x handoff](docs/roadmap/EI-5x-handoff.md).

Work in development, not released:
- [`feature/profiles`](https://github.com/ljramones/BurrToken/tree/feature/profiles) is 0.3.0, adding the SmolLM2, GPT-2, Qwen3 and gpt-oss tokenizers.
- [`feature/native`](https://github.com/ljramones/BurrToken/tree/feature/native) is T8: a native library built with GraalVM Native Image, a C interface and examples in C, C++, Python, Go and Rust. It is built and checked only on Apple-silicon Macs so far.

## Licence

BurrToken is licensed under the [Apache License 2.0](LICENSE). It adapts code from ExpressoInference (Apache 2.0) and uses character data generated with llama.cpp (MIT). See [NOTICE](src/main/resources/META-INF/NOTICE).
