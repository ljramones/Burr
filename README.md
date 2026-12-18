# BurrToken

BurrToken (formerly Burr) is a standalone Java 25 library that encodes text into token IDs and decodes token IDs back into text. NNJava uses it during training and ExpressoInference during inference, so both produce identical token IDs from the same text, tokenizer definition and options. Every ID matches llama.cpp.

Version 0.2.0 supports the Llama 3.1 and Llama 3.2 tokenizer (`gpt2` model, `llama-bpe` pre-tokenizer). More tokenizer families are planned for 0.3.0. The runtime jar is about 67 KB and needs nothing outside the JDK.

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

## Speed

`Tokenizer.encode` uses the packed encoder by default and forgets everything when it returns. `newEncoder()` gives an encoder that remembers the words it has seen, which pays off when the same text comes back, as with a chat prompt that grows each turn. See [choosing an encoder](qualification/scalar/README.md#choosing-an-encoder). The [research note](docs/research/Burr-Packed-Encoder.md) explains how the encoder works and credits the projects whose ideas it uses.

Scored benchmark of the released classes, night of 17 December 2026, Apple M4 Max, one thread. Each prompt of 4,096 or 32,768 tokens was encoded repeatedly. Times are per encode; noise between identical builds was 0.5% at 4K and 0.7% at 32K, and every result below is clear of it.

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

Encoding new text that the encoder has not seen is the harder test. That half of the benchmark was stopped by macOS background indexing and has not yet been measured for this release; it will be added when it has.

[Benchmark method](docs/evaluation/Burr-M4-Benchmark-Process.md)

## Project concept

Read the [current concept](docs/concept/Burr-Concept.md) or the [original draft 0.1 PDF](docs/concept/Burr-Concept.pdf).

## Project design

The design proposal (0.1, 16 December 2026) describes Burr’s architecture, its encoding and decoding contracts, and how ExpressoInference would adopt it as the first consumer. Read it in [Markdown](docs/design/Burr-Design.md) or [PDF](docs/design/Burr-Design.pdf).

## Project roadmap

The roadmap (proposal 0.1, 16 December 2026) sets out the milestones for releasing Burr and the checks ExpressoInference must pass before entering phase 5b-1. Read the [current roadmap](docs/roadmap/Burr-Roadmap.md), the [original proposal PDF](docs/roadmap/Burr-Roadmap.pdf), or the [EI Phase 5x handoff](docs/roadmap/EI-5x-handoff.md).

## Licence

BurrToken is licensed under the [Apache License 2.0](LICENSE). It adapts code from ExpressoInference (Apache 2.0) and uses character data generated with llama.cpp (MIT). See [NOTICE](src/main/resources/META-INF/NOTICE).
