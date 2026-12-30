# Eukleis

Pure Kotlin Multiplatform cryptography, with an API modelled on [noble](https://paulmillr.com/noble/). Say "YOO-klice", from Greek *eu* (good) and *kleis* (key).

> **Status:** early development, and nothing has been audited. `core`, `hashes`, `curves` and `ciphers` have every function that the table below lists.

## Modules

| Module | Published as | Planned for v0.1 |
|---|---|---|
| `core` | `dev.eukleis:eukleis-core` | Byte helpers, constant-time comparison, secure random |
| `hashes` | `dev.eukleis:eukleis-hashes` | SHA-256, HMAC-SHA256, HKDF-SHA256 |
| `curves` | `dev.eukleis:eukleis-curves` | secp256k1: ECDSA, ECDH, BIP-340 Schnorr. P-256: ECDSA, ECDH |
| `ciphers` | `dev.eukleis:eukleis-ciphers` | AES-256-GCM, ChaCha20-Poly1305, XChaCha20-Poly1305 |
| `bundle` | `dev.eukleis:eukleis` | All of the above in one dependency |
| `testkit` | not published | Test helpers |
| `benchmarks` | not published | Speed measurements |
| `constanttime` | not published | Check that the machine code has no branch that depends on a secret |

Targets: JVM (Android apps use this one too), iOS and macOS on arm64, Linux on x64 and arm64, JS and Wasm.

## Documentation

For users of the library:

- [`core`](docs/core.md): the four functions, and the random source of each platform
- [`hashes`](docs/hashes.md): SHA-256, HMAC-SHA256 and HKDF-SHA256, and the speed of SHA-256 on the JVM
- [`curves`](docs/curves.md): keys, ECDSA and ECDH on secp256k1 and P-256, the Schnorr signatures of BIP-340, and the speed on Wasm
- [`ciphers`](docs/ciphers.md): XChaCha20-Poly1305, ChaCha20-Poly1305 and AES-256-GCM, the rules for nonces, and the speed

For contributors:

- [Building](docs/building.md): Gradle tasks, API files, lock files and dependency checksums
- [Code conventions](docs/conventions.md): where tests go, and which exceptions a function declares
- [Test vectors](docs/test-vectors.md): how the tests read the published vector files
- [Releasing](docs/releasing.md): tags, failed releases and secrets
- [Axiomatic design review](docs/axiomatic.md): which parts of the public API depend on each other, and proposed changes

## Licence

[MIT](LICENSE). See [NOTICE](NOTICE) for noble's licence.
