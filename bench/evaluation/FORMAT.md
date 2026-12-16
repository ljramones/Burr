# Local kit and scoring formats

Give local Codex the commission in `Burr-M4-Evaluation.md`. The attached files provide synthetic input, host identification and offline scoring. The local session must connect to the existing Burr and llama.cpp harnesses. These helpers contain no tokenizer or benchmark timer. They have not been executed in the cloud. Test them locally before use. Read the included prior-art note for primary sources.

Use native Java 25 from this directory. Keep all files with IDs or private inputs outside Git. The sample commands consume files produced locally. They do not authorize a timing window.

## Exact ID comparison

```sh
java Score.java exact plan.tsv llama.tsv burr.tsv
```

All tables are UTF-8 TSV with one header and LF row separators. Names below are shown space-separated for readability. Use literal tabs in files. Use safe ASCII keys containing only letters, digits, dot, underscore and hyphen.

- Plan header is `case input_sha256`. Predeclare each case in order exactly once. Check the full case list independently before scoring. Use case IDs from the JSON lines and separate names for the original fixtures.
- Each output header is `case input_sha256 ids`. Use decimal IDs separated by single spaces in the final column. Use a single dash for no IDs. Never include BOS or EOS by default.
- Bind the digest to the actual input consumed. Use SHA-256 of a sequence of UTF-8 fields, each preceded by its byte length as an unsigned 64-bit big-endian integer. Fields in order are case ID, profile identity, resolved policy identifier, authorized span manifest identity and exact text. Use lowercase hex. Compute the digest independently on each side. Freeze policy mappings and units before use.
- Record control positions, provenance, inverse decoding and path coverage separately. For streaming, compare the final IDs at each full text snapshot. Capture the first mismatch in a private local diagnostic.

## Per-cell paired timings

```sh
java Score.java pairs blocks.tsv 12
```

Use the actual planned block count in place of 12. Header is `cell_sha256 block order ops ns1 ns2 ns3 ns4`. Keep one file per comparison and workload. The digest binds the frozen comparison manifest including machine, both builds, options and workload. Number valid blocks from 1. Each row records ABBA or BAAB, equal operations per timed interval and four positive integer total durations in nanoseconds in chronological order. One operation means one full identical request, trajectory or batch as predeclared. Keep all original samples and dispositions separately.

The scorer calculates a ratio of the two within-block mean times, then the median across blocks. Positive microseconds saved favour B. A descriptive block bootstrap is emitted from ten blocks upwards. It assumes exchangeable blocks. Do not treat correlated repeats as independent evidence. Use the existing protocol for conflicts, drift and final stability decisions. Compute p95 and allocation figures from individual local measurements separately.

## Vocabulary screen

```sh
java Score.java vocab holdout.tsv 500
```

Replace 500 with the frozen number of nonempty documents. Header is `domain document utf8_bytes llama_ids bpe_ids super_ids all_lossless`. Use opaque globally unique document keys and positive integer counts, not sequences. Mark `yes` only after all three exact round trips were checked. Compare the document keys and byte hashes against the held-out manifest before scoring. Grouped totals are descriptive. Estimate uncertainty and inspect tail regressions separately.

## Local negative controls

Before real scoring, check a known matching output, then mutate a disposable ID, flip a digest and remove a row. Each corrupted comparison must fail. With A taking 2000 ns and B 1000 ns for one operation, both ABBA and BAAB must yield 2.0× and 1 microsecond saved. Reject mixed manifests. A synthetic count row with Llama 100, ordinary BPE 80 and SuperBPE 60 should yield 40% and 25% fewer IDs respectively. Reject duplicate documents and failed byte recovery. These are arithmetic expectations only.
