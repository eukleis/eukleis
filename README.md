# Eukleis

Kotlin Multiplatform cryptography, with an API modelled on [noble](https://paulmillr.com/noble/). It is written in Kotlin, and uses the AES and SHA-256 instructions and the vectors of the processor [where possible](#hardware-acceleration). Say "YOO-klays", from Greek *eu* (good) and *kleis* (key).

> **Status:** early development, and nothing has been audited. `core`, `hashes`, `curves`, `ciphers` and `pq` have every function that the table below lists.

## Modules

| Module | Published as | Planned for v0.1 |
|---|---|---|
| `core` | `dev.eukleis:eukleis-core` | Byte helpers, constant-time comparison, secure random |
| `hashes` | `dev.eukleis:eukleis-hashes` | SHA-256, SHA-512, SHA-3, SHAKE, Keccak-256, HMAC-SHA256, HKDF-SHA256 |
| `curves` | `dev.eukleis:eukleis-curves` | secp256k1: ECDSA, ECDH, BIP-340 Schnorr. P-256: ECDSA, ECDH. Curve25519: X25519, Ed25519 |
| `ciphers` | `dev.eukleis:eukleis-ciphers` | AES-256-GCM, ChaCha20-Poly1305, XChaCha20-Poly1305 |
| `pq` | `dev.eukleis:eukleis-pq` | ML-KEM-512, ML-KEM-768, ML-KEM-1024: key encapsulation against quantum computers |
| `bundle` | `dev.eukleis:eukleis` | All of the above in one dependency |
| `testkit` | not published | Test helpers |
| `benchmarks` | not published | Speed measurements, and whether times depend on a secret |
| `constanttime` | not published | Check that the machine code has no branch that depends on a secret |

Targets: JVM (Android apps use this one too), iOS and macOS on arm64, Linux on x64 and arm64, JS and Wasm.

## Hardware acceleration

Most processors have instructions for AES. They are much faster than other code for it, and read no table whose timing can tell something about the key. Many processors have instructions for SHA-256 too. Processors also have vectors, which hold several numbers and compute with all of them at once (SIMD). ChaCha20 gets faster with those. Eukleis uses all three where it can:

| Target | `Aes256Gcm` | `ChaCha20Poly1305`, `XChaCha20Poly1305` | `sha256`, `Sha256` |
|---|---|---|---|
| macOS, iOS | AES instructions | vectors (NEON) | SHA-256 instructions |
| Linux on arm64 | AES instructions, or Kotlin code when the processor has none | vectors (NEON) | SHA-256 instructions, or Kotlin code when the processor has none |
| Linux on x64 | AES instructions, or Kotlin code when the processor has none | vectors (AVX2, or SSE2 when the processor has no AVX2) | SHA-256 instructions, or Kotlin code when the processor has none |
| JVM | Kotlin code | Kotlin code | the SHA-256 of the JDK, which uses the instructions when the processor has some |
| Android 11 and later | for most messages of 512 bytes or more, the cipher of the system, which uses the AES instructions when the processor has some. For [the others](docs/ciphers.md#the-cipher-of-android), Kotlin code | Kotlin code | for a message of 1 KiB or more, the SHA-256 of the system, which uses the instructions when the processor has some. For [the others](docs/hashes.md#which-code-computes-sha-256), Kotlin code |
| Android 10 and earlier | Kotlin code | Kotlin code | Kotlin code |
| JS, Wasm | Kotlin code | Kotlin code | Kotlin code |

HMAC-SHA256 and HKDF-SHA256 use the SHA-256 instructions on macOS, iOS and Linux, and Kotlin code on the other targets.

The results are the same everywhere. On Linux x64, long messages are 24 times as fast with the AES instructions, 3.6 times as fast with the vectors, and 8 times as fast with the SHA-256 instructions. [`hashes`](docs/hashes.md#speed) has the speed of SHA-256 on the other targets. With the cipher of Android, `encrypt` is 12 and 19 times as fast for 256 KiB on two ARM processors of servers. The speed on a phone is not measured yet.

**Why AES stays on Kotlin code on the JVM.** Kotlin code on a JVM cannot use the instructions itself, and the AES cipher of the JDK can. But HotSpot, the usual JVM, uses them only once it has compiled that cipher, after many calls. Until then the JDK takes bytes from tables, at places that depend on the key. The time of such a read can tell other programs on the computer something about the key. The Kotlin code is slower, but has no such tables. If speed matters more to you, use the cipher of the JDK: [`ciphers`](docs/ciphers.md#aes-256-gcm) says how, and the two can read each other's messages. Android has neither HotSpot nor that cipher. From Android 11 on, the cipher of the system reads no such tables when the processor has AES instructions or vectors. So `Aes256Gcm` calls it there, [where that is a gain](docs/ciphers.md#the-cipher-of-android).

The JDK has ChaCha20-Poly1305 too, without tables. It is faster than the Kotlin code for long messages and slower for short ones, so [that choice](docs/ciphers.md#speed) is yours.

**Why SHA-256 does not.** The SHA-256 of the JDK reads no tables at places that depend on the message, with or without the instructions. But its object can keep a part of the message in memory, and for HMAC that part can be the key. So HMAC-SHA256 [stays on Kotlin code](docs/hashes.md#which-code-computes-sha-256) there.

**Why JS and Wasm stay on Kotlin code.** Browsers offer AES and SHA-256 in `crypto.subtle`, which returns a promise. `encrypt` and `sha256` return the result itself.

The other algorithms are Kotlin code on every target.

## Security

JS cannot give strong timing guarantees, and neither can Wasm or the JVM. So the time of a function can tell something about a key there, and on JS it is known to. [SECURITY.md](SECURITY.md) lists what Eukleis protects, how that was checked, and the known limits. It also says how to report a vulnerability in private.

## Documentation

For users of the library:

- [`core`](docs/core.md): the four functions, and the random source of each platform
- [`hashes`](docs/hashes.md): SHA-256, SHA-512, SHA-3, SHAKE, Keccak-256, HMAC-SHA256 and HKDF-SHA256, and the speed
- [`curves`](docs/curves.md): keys, ECDSA and ECDH on secp256k1 and P-256, the Schnorr signatures of BIP-340, X25519, Ed25519, and the speed on Wasm
- [`ciphers`](docs/ciphers.md): XChaCha20-Poly1305, ChaCha20-Poly1305 and AES-256-GCM, the rules for nonces, and the speed
- [`pq`](docs/pq.md): ML-KEM, its keys and ciphertexts, and the speed

For contributors:

- [Building](docs/building.md): Gradle tasks, API files, lock files and dependency checksums
- [Code conventions](docs/conventions.md): where tests go, and which exceptions a function declares
- [Test vectors](docs/test-vectors.md): how the tests read the published vector files
- [Releasing](docs/releasing.md): tags, failed releases and secrets
- [Axiomatic design review](docs/axiomatic.md): which parts of the public API depend on each other, and proposed changes

## Licence

[MIT](LICENSE). See [NOTICE](NOTICE) for noble's licence.
