# Burr

Burr is a standalone Java 25 library in development for encoding text into token IDs and decoding those IDs back into text. Its goal is for NNJava during training and ExpressoInference during inference to produce identical token IDs from the same prepared input, tokenizer definition, and encoding options.

## How Burr works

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

The pieces differ, and so do the numbers: `␣text` is 1495 for Llama 3 and 1694 for SmolLM2.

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

### What is different about Burr

```mermaid
flowchart TB
    file["Model file<br/>vocabulary, merges and family name"] --> prepare["Prepare: check the family, compute the fingerprint"]
    prepare --> check{"Can the fast encoder give<br/>exactly the reference's IDs?"}
    check -- "yes, shown at preparation" --> fast["Fast encoder<br/>whole words first, remembers recent words,<br/>merges words side by side"]
    check -- no --> reference["Reference encoder<br/>step by step, as llama.cpp does"]
    fast --> same["The same IDs as llama.cpp"]
    reference --> same
```

- **Exact, and checked.** Every supported family is compared with llama.cpp, the open-source engine many people use to
  run models on their own machines, number for number on thousands of texts in many scripts. That includes the cases
  where the result surprises: llama.cpp treats some tokens as control markers by their name alone, and Burr does too.
- **Refuses rather than guesses.** An unknown family, broken text, or a byte that a vocabulary cannot write stops with
  an error that says where, never with quietly changed numbers. Dropping such bytes, as llama.cpp does, is an option
  the caller must ask for.
- **A fingerprint for every tokenizer.** Each prepared tokenizer has an identity computed from its rules, vocabulary and
  settings. The trainer (NNJava) and the inference engine (ExpressoInference) compare it before they exchange a single
  number.
- **Two encoders, one answer.** A plain reference encoder serves every family. A fast encoder looks up whole words
  before merging, remembers words it has seen and merges several words side by side. It finds word boundaries 64 bytes
  at a time with bit operations and Java's Vector API. It is used only where Burr has shown, when
  the tokenizer is prepared, that it cannot change a number. On development text it is more than ten times faster than
  the reference.
- **Small and self-contained.** One jar of under 100 KB, pure Java 25, no native code and no other libraries. The
  vocabulary comes from the model file the caller already has; Burr never ships one.
- **Private by default.** A plain call forgets the text when it returns. An encoder that remembers words to save time
  belongs to one caller, and a shared word table is meant for one trusted job, such as a training run, never for
  different users.

The fast encoder builds on ideas published by Gigatoken (Marcel Rød), Hugging Face Tokenizers and tuetoken
(Vadim Borisov); the code is Burr's own. See [the packed encoder notes](docs/research/Burr-Packed-Encoder.md#credit) and
the [prior-art survey](docs/research/Burr-Tokenization-Prior-Art.md).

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
| `smollm` | SmolLM2 135M | Fast (scalar and vector) | 0.3.0 |
| `gpt-2` | GPT-2 (llama.cpp's test vocabulary) | Fast (scalar and vector) | 0.3.0 |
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
