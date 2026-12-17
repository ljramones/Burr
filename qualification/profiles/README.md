# Byte-level families against llama.cpp

Burr's general path (`Profile`, `GeneralEncoder`) copies the tokenizer of llama.cpp b12977 (commit 1579b02) for the
families in `Profile.GENERAL`. These tools check it against that build.

| File | What it does |
|---|---|
| `flags.cpp` | Prints llama.cpp's class for every code point, as runs. |
| `character_table.py` | Turns that into `CharacterTable.java`. Rerun it only when the pinned llama.cpp changes. |
| `corpus.py` | Builds the texts: 300 development documents (the warm set, never scored), the 124 conformance cases, and 4,000 generated strings that mix scripts, digits, spaces, controls and special-token names (seed 20261217). |
| `any.cpp` | llama.cpp oracle: one line of IDs per text, for a vocabulary-only GGUF, with special parsing on or off. |
| `dec.cpp` | llama.cpp oracle: the text of each line of IDs, with special rendering on or off. |
| `attr.cpp` | llama.cpp oracle: every token's attributes after llama.cpp's own changes by name, and whether it ends generation. |
| `ProfileCheck.java` | Compares Burr with those outputs, and checks the Llama 3.1 identity and IDs are unchanged. |

The documents come from private projects, so the texts and oracle outputs stay out of the repository.

## Running it

```sh
L=~/.cache/expresso-oracle/llama.cpp-1579b0254527/src; LIB=$L/build/bin; M=$L/models
clang++ -std=c++17 -O2 -I$L/include -I$L/ggml/include any.cpp -L$LIB -Wl,-rpath,$LIB -lllama -lggml -lggml-base -o any
clang++ -std=c++17 -O2 -I$L/include -I$L/ggml/include dec.cpp -L$LIB -Wl,-rpath,$LIB -lllama -lggml -lggml-base -o dec
python3 -I corpus.py <warm .docs> <conformance inputs.tsv> all.hex
./any $M/ggml-vocab-gpt-2.gguf all.hex 0 > gpt-2-0.ids; ./any $M/ggml-vocab-gpt-2.gguf all.hex 1 > gpt-2-1.ids
./dec $M/ggml-vocab-gpt-2.gguf gpt-2-1.ids 0 > gpt-2.dec0; ./dec $M/ggml-vocab-gpt-2.gguf gpt-2-1.ids 1 > gpt-2.dec1
javac --release 25 -cp ../../target/classes -d cls ProfileCheck.java
java -Xss8m -cp ../../target/classes:cls org.dynamisengine.burr.ProfileCheck gguf $M/ggml-vocab-gpt-2.gguf all.hex gpt-2-0.ids gpt-2-1.ids
java -cp ../../target/classes:cls org.dynamisengine.burr.ProfileCheck decode $M/ggml-vocab-gpt-2.gguf gpt-2-1.ids gpt-2.dec0 gpt-2.dec1
java -Xss8m -cp ../../target/classes:cls org.dynamisengine.burr.ProfileCheck llama <Llama 3.1 definition.bin> all.hex
```

`gguf` encodes with `skipMissingBytes`, as llama.cpp drops such bytes, and also counts the texts Burr refuses by default.
llama.cpp's test files have no SmolLM2 vocabulary; one is made from SmolLM2-135M's tokenizer files with pre `smollm`.

## Result, 17 December 2026

4,424 texts, each encoded with special parsing off and on (8,848 encodes), each decoded with special rendering off and on.

| Vocabulary | Encodes | IDs | Differ | Refused by default | Decodes differ | Streamed decodes differ |
|---|---:|---:|---:|---:|---:|---:|
| GPT-2 (`gpt-2`) | 8,848 | 4,338,729 | 0 | 0 | 0 | 0 |
| SmolLM2 (`smollm`) | 8,848 | 3,741,001 | 0 | 1,834 | 0 | 0 |
| Qwen3 0.6B (`qwen2`) | 8,848 | 3,204,830 | 0 | 0 | 0 | 0 |
| gpt-oss 20B (`gpt-4o`) | 8,848 | 2,991,846 | 0 | 0 | 0 | 0 |

Token classes (normal, control, user-defined, unknown, unused) and ends of generation also match llama.cpp for every
token: GPT-2 50,257, SmolLM2 49,152, Qwen3 151,936 (including `</s>`, which llama.cpp makes a control end token by name),
gpt-oss 201,088 (including `<|channel|>` and the other tokens it always renders) and Llama 3.2 128,256.

Refused texts hold one of the bytes SmolLM2 has no token for (for example U+0004); llama.cpp drops them.

Llama 3.1 (the real 128,256-entry definition): identity still
`burr.llama31-bpe.v1:18dce9a168352b6fb4fbcd86a0a0355b68b3488f16db6a889e3c70370594d3e3`. Over the same 8,848 encodes
(3,013,187 IDs) the packed encoder, the reference and the general path with Llama 3's rules give the same IDs.

## Real model files, 17 December 2026

The same 4,424 texts, special parsing off and on, against llama.cpp loading each file vocabulary-only. Each file's
SHA-256 was checked against its download page.

| File | Burr path | Identity | Encodes | Differ |
|---|---|---|---:|---:|
| Llama-3.2-1B-Instruct-Q4_K_M.gguf | Llama 3.1 profile, packed encoder | `burr.llama31-bpe.v1:18dce9a1…` | 8,848 | 0 |
| Meta-Llama-3.1-8B-Instruct-Q4_K_M.gguf | Llama 3.1 profile, packed encoder | `burr.llama31-bpe.v1:18dce9a1…` | 8,848 | 0 |
| Qwen3-0.6B-Q8_0.gguf (`qwen2`) | general path | `burr.bpe.v1:4a7da5ed…` | 8,848 | 0 |
| gemma-3-1b-it-Q4_K_M.gguf (SentencePiece) | not yet; family prototype | | 8,848 | 0 |
| gpt-oss-20b-MXFP4.gguf (`gpt-4o`) | general path | `burr.bpe.v1:e0b58e31…` | 8,848 | 0 |

Llama 3.2's tokenizer is the qualified Llama 3.1 definition, entry for entry, so Burr 0.1.0 already serves it. The
prototype is the survey code in `.benchmark-evidence/trial-20261217-library/families`, not part of the library.

## Fast encoder for GPT-2 and SmolLM2, 17 December 2026

The packed encoder now splits text by the GPT-2 rule as well (SmolLM2: every digit first stands alone). It serves a family
only when merging the bytes of every normal token gives that token, so looking up whole pieces first cannot change an ID;
both vocabularies pass. Text with a byte that has no token goes to the reference, which refuses or drops it.

| Check | GPT-2 | SmolLM2 |
|---|---:|---:|
| llama.cpp texts (8,848 encodes), per-call and remembering encoders | 0 differ | 0 differ |
| Random awkward text, packed against reference (600,000 encodes each) | 0 differ | 0 differ |

Indicative speed on 13.1 MB of development documents (medians of seven rounds; Mac in use, not the benchmark protocol):

| Vocabulary | Reference | Packed, per call | Packed, remembering |
|---|---:|---:|---:|
| SmolLM2 | 7.1 MB/s | 130.1 MB/s | 161.3 MB/s |
| GPT-2 | 8.7 MB/s | 138.3 MB/s | 172.9 MB/s |
| Llama 3.2, scalar, for comparison | 16.5 MB/s | 185.1 MB/s | 238.1 MB/s |
