# Standalone candidate

Build with JDK 25 and Maven using `mvn clean verify`. The development artifact is `org.dynamisengine:burr:0.1.0-SNAPSHOT`. It has zero production dependencies. The proposed first immutable coordinates are `org.dynamisengine:burr:0.1.0`, subject to the T3 decision.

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

Read `TokenizerDefinition.SCHEMA`, `tokenizer.definitionDigest()` and the loaded `Tokenizer.libraryVersion()` for the EI fixture. The identity calculation hashes the effective data independently of the GGUF key order. The Python qualification client computes the expected digest separately using the native classifier and exported model data. [Pinned checkpoint vector](identity-vector.json)

## Qualification boundary

The software suite uses a synthetic byte vocabulary for fast tests. The host suite compares the packaged runtime directly with new llama.cpp outputs and the original ledgers. It checks partial UTF-8, control rendering, empty input, stream closure, chunk boundaries, caller mutation, shared use and changed definitions. Use the [host verification command](../t0/README.md). The runtime jar is a development candidate. Formal T2 and T3 closure require the reviewed contract, versioned conformance bundle, sealed evidence and release decision.
