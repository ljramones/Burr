# Burr handoff to ExpressoInference

## Ownership and timing

Claude’s EI session owns the adapter and Gates A–E. Start untimed CPU preparation on an isolated EI branch now, alongside Phase 4. First run the Gate A recipe through released EI 0.3.0 and record the independent EI result. Then prepare the receipt fixture, the prefill-boundary assertion and a candidate adapter. Record the candidate jar checksum in branch evidence. Burr supplies the approved immutable dependency and pinned suite at T3. Run the formal gates against that dependency.

5b-1 requires Phase 4 and qualified 5x. 5b-2 retains chat rendering. Larry authorizes CPU timing and live captures separately. Check that the CI GPU lane is idle, follow protocol v2 for timings and take the shared GPU lock for captures. Use the four original capture sets on the approved host.

## Receipt fixture agreed with Burr

| EI Java record component | EI text key | Expected value on the qualified checkpoint |
| --- | --- | --- |
| `tokenizerDigest` | `tokenizer.sha256` | Existing EI 0.3.0 digest of raw GGUF tokenizer metadata in file order, excluding `tokenizer.chat_template`. Value `e7d3803fd25fa8be6864f6407213a6769df77c3811dca9731b57ee2efb0104e5`. |
| `tokenizerLibraryVersion` | `tokenizer.library.version` | Implementation version of the Burr jar actually loaded. Compare with the build pin and flag missing version metadata in a packaged build. |
| `tokenizerDefinitionSchema` | `tokenizer.definition.schema` | `burr.llama31-bpe.v1` for this candidate. |
| `tokenizerDefinitionDigest` | `tokenizer.definition.sha256` | The 64 lowercase SHA-256 hex digits of the effective definition, `18dce9a168352b6fb4fbcd86a0a0355b68b3488f16db6a889e3c70370594d3e3`. |

Check the GGUF digest against the old receipt and the definition fields against Burr’s independent vector. Include a wrong-version fixture and an incompatible-definition fixture. EI owns the text serialization of new fields. At 5x, pin the published Burr bundle by SHA-256 in the installer. The v0.3.0 installer specifies four prerequisite archives. The complete clean consumer install adds Burr and EI itself. Record all six archive names and checksums. [Identity vector](../../qualification/scalar/identity-vector.json)

## Gate A reconstruction

Read these Git blobs from DynamisGPU commit `0d7c7f56d110a87d6f38ae1d2201b4c1f2b0800b`. Preserve original bytes, including existing line endings. Both calls use explicit BOS insertion and disable special-token recognition.

1. **Short source.** Decode `README.md` and `docs/primitives.md` as UTF-8. Join with two LF characters. Keep the first 40,000 Unicode code points and encode to UTF-8. Its SHA-256 is `7c6177d28349afc815a58635c8021d8fe1766efb1ec1efc4423dddafdece0cf5`.
2. **Extra source.** Join the entire byte contents of `docs/primitives.md`, `docs/compute-runtime.md` and `docs/roadmap.md`, in that order, with two LF bytes. Its SHA-256 is `39ceadf10c72c5f598d6d9f39c6e99a5b07bc0e48911834cc43d3ac9a6a2f2ce`.
3. **Encode the sources separately.** With zero-based, end-exclusive slices, the 4K ledger is `shortIDs[0:4224]`. The 32K ledger is `extraIDs[0:28673] + shortIDs[1:4224]`. The slice removes the second BOS and preserves the historical boundary. Retain the original CSV hashes.
4. **Observe the adapter.** Assert all IDs against the ledgers. At the actual EI prefill boundary compare the first 4,096 or 32,768. Bind the following 128 teacher-forced IDs to that same verified sequence. A disposable wrong ID must fail at its index before model execution. Keep the saved-ID benchmark as an independent check.

Both the released EI jar and the standalone Burr candidate reproduced these ledgers on CPU. Gates A–E still require the consuming EI candidate. Gate C compares four live outputs individually, at 4K and 32K in default and fast exact modes. [Baseline manifest](../../qualification/t0/manifest.json) · [Reproduction instructions](../../qualification/t0/README.md)

## EI results returned on 16 December 2026

Claude independently reconstructed both ledgers with EI v0.3.0. All 4,224 and 32,896 IDs matched, including each 128-ID continuation. Changing ID 32,767 failed at that index before model execution.

EI branch `p5x/burr-adapter`, commit `122bdfce2fd563a792fa8c0a62582f9f65f9865d`, used snapshot jar SHA-256 `da60ce7c26004a7cfccf41f83456d85b66ce5576b2e64918fcd8c8b599de3685` from its isolated Maven repository. All 18 CPU tests passed. EI’s llama.cpp comparison through the adapter matched 2,660 encodes, 5,320 decodes and 128,256 pieces per display mode. EI retains its existing API, character table and test sources through the release handoff.

| EI evidence file held by the maintainer | SHA-256 |
| --- | --- |
| `gate-a-ei-0.3.0/result.txt` | `afdc69b90b923a35bec552b180563549534a3a6ffcd19c0a6c8ef64484a7ce67` |
| `branch-cpu-tests-1.log` | `eb60ff1cc3a4d883835f480591a78e2dca38f29b4d54f219c2bff32e42cfb34f` |
| `tokenizer-parity-adapter.log` | `bb06b8267e1917c36f5341efc4e58e6e5577b3ba3d1a18a77dbb9efcd6645d3b` |

At `122bdfc` the checkpoint test calls `LedgerCheck.require` and checks the length of the returned prompt. The capture driver still reads saved IDs. To qualify A, C and E, pass the verified prompt directly into the text-driven capture’s `session.prefill`, use its corresponding 128 verified continuation IDs and record their digests with each outcome. Inject a wrong text-path ID and assert that prefill was never invoked. Keep the saved-ID control available.

Burr adopted `Automatic-Module-Name: org.dynamisengine.burr`. At T3, pin the published bundle in EI’s `.github/scripts/install-bundles.sh`, verify all six archives in an empty repository and run the released suite through the real adapter. For Gate D, test a supported definition with the wrong expected identity as well as a wrong library version. Burr exposes `Tokenizer.prepare(definition, expectedDefinitionId)`. The full EI suite, four live capture comparisons, timing and the adoption decision remain open. [Burr package record](../../qualification/releases/0.1.0/README.md)
