# Standalone candidate

Build with JDK 25 and Maven using `./mvnw clean verify`. The staged candidate uses `org.dynamisengine:burr:0.1.0` and has zero production dependencies. Publication requires the T3 decision.

## Caller contract

Supply ordered vocabulary strings, token types, ranked merges, control IDs, profile selectors and effective settings to `TokenizerDefinition`. The constructor snapshots the arrays. `Tokenizer.prepare` validates the byte alphabet, merge references, controls and bounds before returning a shared immutable tokenizer. Preparation allows up to 1,000,000 merges, 4,096 UTF-16 units per entry, 64 Mi UTF-16 units of definition text and 256 control tokens. Supported defaults are in the [T0 profile](../t0/README.md).

```java
var definition = new TokenizerDefinition("gpt2", "llama-bpe", Map.of(),
        vocabulary, tokenTypes, rankedMerges, bosId, eosId);
var tokenizer = Tokenizer.prepare(definition);
int[] ids = tokenizer.encode("Hello", EncodeOptions.RAW);
byte[] firstPiece = tokenizer.tokenBytes(ids[0], false);
String output = tokenizer.decode(ids, false);
```

For streaming, create one `tokenizer.newDecoder(renderSpecial)` per request. Pass committed IDs to `accept`, join its emitted strings and append `finish()` on normal completion. `abort()` discards pending UTF-8 and cleanup suffixes. A failed write closes that stream. Closed decoders reject later operations.

## Definition identity v1

All integers are big-endian 32-bit values. Text is strict UTF-8 preceded by its byte length. Hash the following sequence using SHA-256.

1. The length-prefixed domain `burr.llama31-bpe.v1`, then BOS and EOS IDs. This domain fixes the resolved profile, byte mapping, encoding defaults, normalization and decoding rules. Change the schema if any fixed semantics change.
2. The transition count and each packed classifier transition, in code point order.
3. The vocabulary count, then each length-prefixed piece and token type, in ID order.
4. The merge count, then each length-prefixed merge string in rank order.

A caller with a training or deployment pin can use `Tokenizer.prepare(definition, expectedDefinitionId)`. A mismatch raises `IDENTITY_MISMATCH` before a tokenizer escapes. Read `TokenizerDefinition.SCHEMA`, `tokenizer.definitionDigest()` and the loaded `Tokenizer.libraryVersion()` for the EI fixture. The identity calculation hashes the effective data independently of the GGUF key order. The Python qualification client computes the expected digest separately using the native classifier and exported model data. [Pinned checkpoint vector](identity-vector.json)

## Qualification boundary

The software suite uses a synthetic byte vocabulary for fast tests. The host suite compares the packaged runtime directly with new llama.cpp outputs and the original ledgers. It checks partial UTF-8, control rendering, empty input, stream closure, chunk boundaries, caller mutation, shared use and changed definitions. Use the [host verification command](../t0/README.md). The runtime jar is a development candidate. Formal T2 and T3 closure require the reviewed contract, versioned conformance bundle, sealed evidence and release decision.

## Handling failures

Catch the usual Java argument, index or state exception. Its `TokenizerFailure` interface identifies the stable code, zero-based position and unit. A position of `-1` with unit `NONE` means the operation has no single offending index. Invalid text identifies a UTF-16 index in the complete input. Invalid IDs in a batch identify a token index, accumulated across successful writes for a stream. Error messages omit prompt and vocabulary text.

```java
try {
    tokenizer.encode(input, options);
} catch (RuntimeException ex) {
    if (ex instanceof TokenizerFailure failure) {
        recordFailure(failure.code(), failure.unit(), failure.position());
    }
    throw ex;
}
```
