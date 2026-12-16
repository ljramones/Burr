# Burr implementation status

**16 December 2026.** Burr 0.1.0 passed standalone CPU qualification on `implementation/t0-t3` at `dd58e7885a6511bd92e77fe58eac11b5e7bacd76`. Later documentation commits record evidence for those bytes. The branch started at `main@69fe397` and preserved the existing extraction under `2a2f9c0`. The release, timing measurements and formal EI gates remain open.

## Checkpoint

| Item | Result and next action |
| --- | --- |
| T0.1–T0.3 · transfer and baseline | Passed. Released EI v0.3.0 at `ae37c7c` and llama.cpp b12977 matched. Both original text ledgers and all 28 stored capture files verified. [Callers, ownership and reproduction](../../qualification/t0/README.md) |
| T0.4 · CPU timing | Native baseline parity passed. The original-source 4,096- and 32,768-ID timing workloads were reconstructed and re-encoded exactly. Obtain Larry’s host window after the 14:25 benchmark, confirm an idle CI lane and run the two prepared commands under measurement protocol v2. [Preparation and procedure](../../qualification/t0/README.md#prepare-the-two-t04-timing-processes) |
| T1 · Java scalar runtime | Passed. Immutable definitions, expected-identity checks, independent digest vectors, explicit options, error positions and caller-owned results verified with the real checkpoint. [Contract](../../qualification/scalar/README.md) |
| T2 · streaming and conformance | Passed. Fresh native parity and packaged replay agreed. Recorded 37,754 streaming comparisons and six negative controls, including a classifier change detected at token index 40. [Results](../../qualification/releases/0.1.0/qualification.json) |
| T3.1 · staging | Passed. Two identical offline builds, home-path and leak checks, and an independent Java consumer using an empty Maven repository. [Checksums, notices, commands and destination](../../qualification/releases/0.1.0/README.md) |
| T3.2–T3.3 · release decision and public resolution | Pending. Complete T0.4, present these exact staged bytes to Larry, then publish and verify the actual download if approved. |
| EI 5x · adoption | Claude owns the adapter and formal Gates A–E. Released EI independently reproduced both ledgers. Candidate adapter `122bdfc` passed 18 CPU tests and llama.cpp parity against the earlier snapshot. After verified T3, pin the published bundle, run an empty six-bundle install and qualify one EI commit. [Receipt keys, evidence and remaining checks](../roadmap/EI-5x-handoff.md) |

Gate C has four pending live comparisons: 4K default, 4K fast exact, 32K default and 32K fast exact. They require Larry’s go and the GPU lock. Use the original four captures and bind each comparison to its verified prefill IDs. Keep EI v0.3.0 as the rollback release. Phase 4 and Larry’s separate 5x decision remain prerequisites for 5b-1.

## Resume

From the repository root, run `git status --short --branch` and `(cd .release-staging/dd58e78 && shasum -a 256 -c SHA256SUMS)`. Compare that inventory with the [reviewed inventory](../../qualification/releases/0.1.0/SHA256SUMS). A fresh checkout can reproduce the identical artifacts from the tested commit using the release instructions. For a portable development check, run `./mvnw clean verify`.

After T3, give 5x priority. T4 needs a named NNJava training workload, its dataset preparation and an exportable checkpoint. Run that workload’s single/batch encoding, packing, mask, position, label, reload and export comparisons. T5 starts with a consumer-requested profile and independent oracle. T6 and T7 wait for EI Phase 7 and Phase 7b respectively. The first checks are equivalence after edits for T6 and residual-cost measurements with predeclared criteria for T7. [Roadmap](../roadmap/Burr-Roadmap.md)

## Governing documents

The concept and roadmap were reconciled at `217d06a`. The design was introduced at `482b1a2`. The roadmap handoff is proposal 0.1, and the implementation commission is revision 1. Run `shasum -a 256 -c docs/implementation/baseline.sha256` from the repository root to verify the files. [Concept](../concept/Burr-Concept.md) · [Design](../design/Burr-Design.md) · [Roadmap handoff](../roadmap/Burr-Roadmap-Handoff.md) · [Commission](Burr-Codex-Commission.md)
