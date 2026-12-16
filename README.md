# Burr

Burr is a proposed standalone Java 25 library for encoding text into token IDs and decoding those IDs back into text. Its goal is for NNJava during training and ExpressoInference during inference to produce identical token IDs from the same prepared input, tokenizer definition, and encoding options.

## Project concept

Read the concept proposal (draft 0.1, 16 December 2026) in [Markdown](docs/concept/Burr-Concept.md) or [PDF](docs/concept/Burr-Concept.pdf).

## Project design

The design proposal (0.1, 16 December 2026) describes Burr’s architecture, its encoding and decoding contracts, and how ExpressoInference would adopt it as the first consumer. Read it in [Markdown](docs/design/Burr-Design.md) or [PDF](docs/design/Burr-Design.pdf).

## Project roadmap

The roadmap (proposal 0.1, 16 December 2026) sets out the milestones for releasing Burr and the checks ExpressoInference must pass before entering phase 5b-1. Read it in [Markdown](docs/raodmap/Burr-Roadmap.md) or [PDF](docs/raodmap/Burr-Roadmap.pdf).
