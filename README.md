# Burr

Burr is a standalone Java 25 library in development for encoding text into token IDs and decoding those IDs back into text. Its goal is for NNJava during training and ExpressoInference during inference to produce identical token IDs from the same prepared input, tokenizer definition, and encoding options.

## Build and verify

Run `mvn clean verify` with JDK 25 to build the CPU-only tokenizer and run its software tests. The development jar is `target/burr-0.1.0-SNAPSHOT.jar`. The runtime and tests are under `src/main/java/` and `src/test/java/`.

The candidate accepts caller-supplied Llama 3.1 tokenizer data, encodes text, decodes bytes and streams committed IDs. For the public API and usage example, see the [scalar contract](qualification/scalar/README.md). To reproduce the checkpoint and native oracle comparisons on the fixture host, see the [T0 baseline](qualification/t0/README.md).

## Project concept

Read the [current concept](docs/concept/Burr-Concept.md) or the [original draft 0.1 PDF](docs/concept/Burr-Concept.pdf).

## Project design

The design proposal (0.1, 16 December 2026) describes Burr’s architecture, its encoding and decoding contracts, and how ExpressoInference would adopt it as the first consumer. Read it in [Markdown](docs/design/Burr-Design.md) or [PDF](docs/design/Burr-Design.pdf).

## Project roadmap

The roadmap (proposal 0.1, 16 December 2026) sets out the milestones for releasing Burr and the checks ExpressoInference must pass before entering phase 5b-1. Read the [current roadmap](docs/roadmap/Burr-Roadmap.md), the [original proposal PDF](docs/roadmap/Burr-Roadmap.pdf), or the [EI Phase 5x handoff](docs/roadmap/EI-5x-handoff.md).
