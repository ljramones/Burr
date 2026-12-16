# Burr adoption across the local roadmaps

**Coordination note · Proposal 0.1 · 16 December 2026**

Copy the relevant passage into each project's planning queue. Preserve the existing milestone numbers. These passages describe proposed dependencies and do not authorize publishing a release.

### ExpressoInference · docs queue item 12

**Phase 5x · Adopt Burr before 5b-1.** After Burr T3 publishes a verified Java 25 release, pin that artifact and qualify the EI adapter. Add 5x to the existing prerequisites for 5b-1. Retain Phase 4 and the separate 5b-2 renderer. Keep EI responsible for GGUF validation, prompt preparation, chat rendering, execution and KV reuse.

Burr owns the reusable llama.cpp suite and character data. EI keeps adapter parity, original prompt fixtures and all four frozen captures. Require identical prompt IDs through the text path, the independent reference match and four byte-identical live results. No re-freeze. Obtain Larry's approval at each release layer, Burr first.

Preserve the tokenizer digest. Record the resolved Burr version beside DynamisMLKernels and DynamisGPU in 5b-1. Test identity production in 5x. Full streaming and replay remain in 5b-1. Assign incremental encoding, allocation reduction, memoization and the ASCII fast path to Burr. EI measures integration in Phases 7 and 7b.

### Barista · B3, B9 and B4

EI remains Barista's authority for tokenization, rendering and execution. It uses its pinned Burr release. Use EI's counts and IDs. Bind the reported tokenizer identity and Burr version to the applicable compatibility and receipt checks. Revalidate changed dependencies. Preserve the separate streaming and chat gates. Add no direct tokenizer dependency.

### Cupping · S5.3, S5.4 and S6

Keep static inspection independent of Burr. Barista passes the eligible GGUF revision to EI for its own validation, including construction of the tokenizer through Burr. Link EI's tokenizer identity and Burr version to integration evidence. Keep scanner coverage, admission and engine compatibility decisions separate.

### Burr · concept section 6

The first required consumer is EI. Complete T0 through T3, then qualify EI 5x before 5b-1. NNJava adoption and later optimization follow independently. Retain the original exactness and independence requirements.
