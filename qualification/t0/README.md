# T0 baseline and transfer record

On 16 December 2026 we ran the released ExpressoInference 0.3.0 jar (commit `ae37c7cc4b3620c92195bcd4c35e4eb3373221f5`) against the pinned llama.cpp b12977 CPU oracle and Llama 3.1 8B Instruct Q4_K_M. Temurin 25.0.4, Python 3.15.3, macOS 27.0.1 arm64. The local development checkout was behind the release, so the verifier reads source blobs by commit and executes the verified release jar.

| Check | Result |
| --- | --- |
| Independent native reference | 2,660 encodes, 5,320 text decodes, all 128,256 byte pieces in both display modes, all EOG flags and 1,564 classifier transitions matched. The freshly generated outputs matched the frozen hashes. |
| Original source to ordered IDs | 4,224/4,224 and 32,896/32,896 matched. These include the 128 teacher-forced IDs after each prompt. |
| Stored numerical evidence | Verified the original SHA-256 of each of 28 files across the four depth/mode sets. Live numerical qualification belongs to EI 5x. |
| T0.4 timing | Open. Larry’s host go, an idle CI GPU lane and measurement protocol v2 govern the run. Model loading and prefill are outside the tokenizer timing interval. |

Claude’s EI session owns 5x, beginning with an independent untimed CPU replay on a branch. Larry owns the timing, hardware and release decisions. Prompt bytes, weights, vocabulary and capture binaries stay on their authorized host. The manifest contains file digests, commits and relative paths. The exact prompt recipe and two independent identity values are in the [EI handoff](../../docs/roadmap/EI-5x-handoff.md).

## Repeat the comparisons

Use JDK 25, Python 3.11+ and Git. Supply the two repositories with the manifest commits available locally, the released engine and kernels jars, the original GGUF, the runner fixture directory and the pinned native build directory containing `tools/` and `build-manifest.json`. EI’s `oracle/build.py` at the pinned revision builds the native tools. The test loads only vocabulary on CPU, and creates temporary working files.

```sh
./mvnw clean verify
python3 -B qualification/t0/verify.py \
  --ei "$EI_REPO" --gpu "$DYNAMISGPU_REPO" \
  --model "$EXPRESSO_GGUF" --fixtures "$EXPRESSO_FIXTURES" \
  --engine-jar "$EI_JAR" --kernels-jar "$KERNELS_JAR" --oracle "$ORACLE_DIR" \
  --candidate target/burr-0.1.0.jar --report target/qualification.json
```

Omit `--candidate` and `--report` for historical EI alone. With the candidate, the verifier uses an EI-side exporter to prepare caller data and launches Burr in a second JVM with only the candidate jar and the test client. It regenerates reference rows, checks every token piece in both modes and exercises both ledgers. The independent identity calculation uses the native classifier.

## File ownership at the pinned EI revision

| EI source or evidence | Transfer decision |
| --- | --- |
| `LlamaTokenizer.java`, `Llama3CharacterClasses.java` | Burr owns scalar splitting, byte-level merges, decode cleanup and character data. EI retains its published baseline and its future public facade. |
| `Gguf.java`, `LlamaModel.java`, `Receipt.java` | EI owns metadata validation, GGUF file-order digest, model compatibility, loading and receipts. |
| `examples/Generate.java`, `examples/CheckpointRun.java`, `bench/BenchRun.java` | EI keeps raw text generation and benchmark callers. Raw generation selects BOS on and special recognition off. Counts are ID array lengths. BenchRun slices the CSV and sends saved IDs straight to prefill. |
| `TokenizerParity.java` | Preserve old-engine comparison by revision. Burr runs standalone comparisons and EI will test the adapter. |
| `src/test/tokenizer/cases.py`, `oracle.cpp`, `character_ranges.cpp` | Portable source copied under `qualification/oracle/` with its EI provenance. Native tools remain qualification dependencies. |
| `src/test/tokenizer/README.md`, `verify.py`, `checkpoint-receipt.json`, `oracle/llama-cpp.json` | Pin generation instructions, verifier and receipts at the EI revision. Keep fresh and replayed evidence distinguishable. |
| `bench/fixtures/tokens-{4k,32k}.csv`, runner reference data and four capture sets | EI owns originals. Burr pins checksums and reconstructs IDs from source blobs. |

The Step 10 short source is the first 40,000 Unicode code points of a two-document string. The Step 12 preparation script describes exactly how to extend it. Step 13 records both ledger hashes and the three additional document hashes. The verifier matches the source hashes before encoding. [Manifest](manifest.json) · [Fresh EI receipt](oracle-receipt.json)

## Profile contract

The baseline accepts `gpt2/llama-bpe`, 128,256 ordered vocabulary entries and ggml types 1 (normal) and 3 (control). It resolves BOS 128000, EOS/EOT 128009 and EOG IDs 128001, 128008 and 128009 on this checkpoint. BOS and space cleanup default on. EOS/SEP insertion, a space prefix, extra-whitespace removal, NFC, lowercasing and accent stripping default off. Other values for those flags are unsupported.

Ordinary encoding rejects unpaired UTF-16 surrogates. It uses the native character ranges, the byte alphabet, ranked BPE pairs and the leftmost equal-rank merge. The explicit BOS option also applies to empty input or text starting with a literal BOS. Special recognition matches controls longest first. Byte pieces may be partial UTF-8. Full decode joins bytes, replaces malformed or incomplete UTF-8 and applies the checkpoint’s ordered punctuation and contraction cleanup. EI bounds file reads and array sizes; Burr additionally caps caller-supplied definitions. [Scalar contract](../scalar/README.md)

## Prepare the two T0.4 timing processes

Run the following outside a timing window with an unused host-local output directory. Preparation verifies hashes, slices the original UTF-8 at the byte boundaries of the pinned ledger and independently re-encodes those slices. Both depths must match exactly. The 32K measurement includes the two encodes and assembly of their ordered IDs.

```sh
python3 -B qualification/t0/prepare-timing.py \
  --ei "$EI_REPO" --gpu "$DYNAMISGPU_REPO" --model "$EXPRESSO_GGUF" \
  --fixtures "$EXPRESSO_FIXTURES" --engine-jar "$EI_JAR" --kernels-jar "$KERNELS_JAR" \
  --out "$TIMING_INPUTS"
```

The resulting private `workloads.json` supplies the two argv arrays for the host’s declared protocol-v2 timing window. Use a fresh process per measurement after the host's cooldown and idle checks. Each process loads the verified EI model vocabulary, prompt and ledger before starting its clock. It reports nanoseconds for full encoding and verifies the result after stopping the clock. Keep model load, prefill, warm-up, GPU work and source reconstruction outside the measured interval. Bind the resulting samples to the host-window record.
