# Security

Eukleis is in early development, and nothing has been audited. This page says how to report a vulnerability, what Eukleis protects, how that was checked, and which limits are known.

## Report a vulnerability

Report it in private: [open a report](https://github.com/eukleis/eukleis/security/advisories/new) on GitHub. The same form is behind *Report a vulnerability* on the Security tab of the repository. Only you and the maintainers can read the report. Please do not open a public issue for it.

If you have no GitHub account, or do not want to use it, send an email to [security@eukleis.dev](mailto:security@eukleis.dev).

Name the version or the commit, the target (such as JVM or iOS), and the function. Code that shows the problem helps the most. An attack that uses one of the known limits below is worth a report too.

There is no release yet, so fixes go to `main`.

## What Eukleis protects

- **Timing.** No branch and no memory address in the source code depends on a private key, on the key of a cipher or of HMAC, on the nonce of a signature, on a shared secret, or on the plaintext of a cipher. `decapsulate` of ML-KEM takes the same path for a wrong ciphertext as for a right one. The length of a message is not a secret. [Timing](#timing) has the exceptions, and says what was checked in the machine code of each target.
- **Memory.** The functions overwrite their copies of keys, nonces, key streams and shared secrets after use. [Memory](#memory) says which copies stay.
- **Random numbers.** `generate`, `randomBytes` and `encapsulate` of ML-KEM read the secure random source of the platform. When it is missing or fails, they throw an exception, and use no other source.
- **Nonces of signatures.** ECDSA computes them from the private key and the message, as RFC 6979 says, and Ed25519 does too, as RFC 8032 says. The Schnorr signatures follow BIP-340, which mixes in random bytes.
- **Nonces of ciphers.** A cipher object refuses to encrypt under a nonce that it has encrypted under before.
- **Input from others.** A public key that is not a point of the curve is refused. X25519 accepts points of the twist, as RFC 7748 asks, and refuses the keys that make every shared secret 0. Ed25519 accepts the 14 public keys of small order, as ZIP 215 asks. A signature for such a key proves nothing. [`verifyStrict`](docs/curves.md#two-rules-for-verifying) refuses every signature for them, and `verify` does not. A public key of ML-KEM has to pass the checks of FIPS 203. `decrypt` returns no part of a message whose tag is wrong.

The tests run published test vectors, such as those of Project Wycheproof, on each target, and for iOS in the simulator. [Test vectors](docs/test-vectors.md) names the sources.

## Known limits

### Timing

A few branches depend on a secret, and show only this:

- whether the tag was right in `decrypt`
- whether bytes are a valid private key, and whether a text is valid hex
- whether a nonce of ECDSA was refused. It is not used then.
- whether a new Schnorr signature passed its own check

The table says how the rest was checked. Only the check for Linux runs again after each change. The others were done once, with Kotlin 2.5.0, and a new version of a compiler or an engine can change the result. Those for the JVM, Wasm and JS were done before SHA-3, SHA-512, X25519, Ed25519 and ML-KEM were added, so they do not cover them.

| Target | Check |
|---|---|
| Linux on x64 and arm64 | CI runs the code that handles secrets under Valgrind, which reports [each branch and address that depends on them](docs/building.md#secrets-in-the-machine-code) |
| macOS | The machine code was checked for signing with ECDSA, Schnorr and Ed25519, for the multiplication of points, for X25519, for the Kotlin code of AES, and for the C code of SHA-256 |
| iOS | None of its own. The code comes from the same compiler as that for macOS |
| JVM | The machine code that HotSpot makes was checked, with JDK 17 and 21 on arm64. [Times were measured](docs/building.md#secrets-in-the-time-of-a-call) with JDK 21. After that, `Sha256` began to call [the SHA-256 of the JDK](docs/hashes.md#which-code-computes-sha-256). Times were measured again with it, on x64, and its machine code was not checked |
| Android | None for the Kotlin code. Android compiles the same class files with a compiler of its own. From Android 11 on, `Aes256Gcm` calls [the cipher of the system](docs/ciphers.md#the-cipher-of-android). Only the part of its source code that chooses between tables and other code was read. `Sha256` calls [the SHA-256 of the system](docs/hashes.md#which-code-computes-sha-256), which was not checked |
| Wasm | The machine code that V8 makes was checked, on arm64 |
| JS | The machine code that V8 makes was checked, on arm64. It has branches that depend on secrets |

**JS cannot give strong timing guarantees, and neither can Wasm or the JVM.** The engine compiles the code while the program runs, and decides itself how.

**On JS, times are known to depend on secrets.** Kotlin represents a `Long` as an object with two halves. Until V8 has fully optimized the code, the carry from one half to the other is a branch, or takes longer for some numbers. Every multiplication of the curves uses `Long`. V8 also stores integers in different ways, depending on their size. So do not use private keys on JS where someone else can measure the times of your program.

**Some processors take longer for some numbers.** On an Apple M5 Pro, ECDH with the private key 1 takes another time than with a random key. The difference is gone when the data-independent timing (DIT) of the processor is on, and Eukleis does not turn it on. With a random number in place of the key 1, there was no difference. [Building](docs/building.md#secrets-in-the-time-of-a-call) has the numbers.

### Memory

- **A key stays in memory as long as its object**, such as a `PrivateKey` or a cipher. No function overwrites it. Once nothing uses the object, the key still stays until the memory is used again.
- **Arrays that a function returns are yours**, such as a shared secret or a decrypted message. So are the arrays that you pass. Eukleis does not overwrite them. Nobody can overwrite a `String`, such as a key in hex from `bytesToHex`.
- **In two rare cases, a function leaves a copy.** One is a number that it refuses as a private key or a nonce because it is too large. The other is a call of `bytesToHex` that finds no memory for its result.
- **Copies can stay on the stack and in registers.** Kotlin code cannot overwrite those. The C code of the ciphers and of SHA-256 on native targets [does](docs/building.md#what-the-c-code-clears).
- **The cipher of Android makes its own copies**, of the key and of messages, and Eukleis cannot overwrite them. From Android 11 on, `Aes256Gcm` calls that cipher for [most messages of 512 bytes or more](docs/ciphers.md#the-cipher-of-android). The copies stay until the memory is used again.
- **The SHA-256 of the JDK and the one of Android can keep a part of the message**, if you never call `digest()` on an object of `Sha256`. After `digest()`, Eukleis resets the object of the platform. According to its source code, the JDK overwrites the message then, from version 11.0.2 on. The one of Android overwrites it at the end of the digest. Only its current source code was read. `signSchnorr` passes the private key, XOR a mask, to the SHA-256 of the JDK, and always calls `digest()`. HMAC-SHA256 and HKDF-SHA256 [do not use these two](docs/hashes.md#which-code-computes-sha-256).
- **A garbage collector can move an array** and leave the old copy behind.

### Nonces

The check for a repeated nonce covers one cipher object. It does not notice a second object with the same key, a restart of the program, or another party that uses the same key. [One nonce, one message](docs/ciphers.md#one-nonce-one-message) says how to avoid these mistakes.

### Physical access

Eukleis has no protection against someone who measures the power use or the radiation of the device.

Someone who causes an error in a computation, for example with heat or a laser, can learn a private key from a wrong signature. `signSchnorr` checks each new signature and does not return a wrong one. `sign` and `signDigest`, which use ECDSA, do not check it. Random bytes in their argument `extraEntropy` make such an attack harder.

`sign` of Ed25519 does not check the signature either, and has no such argument. Ed25519 uses the same nonce each time for one message. So a wrong signature and a right one of the same message are enough to compute the secret number that signs, and with it anyone can sign. If an attacker can get that close to the device, call `verify` with each new signature before you send it, and do not send one that is not valid.

An error in `decapsulate` of ML-KEM can help such an attacker too, when it makes the function accept a changed ciphertext. Nothing checks for that.

### Random numbers on the JVM

`SecureRandom` of the JDK has two fallbacks of its own that Eukleis cannot see. Both take a changed configuration of the JVM. [Random sources](docs/core.md#random-sources) describes them.
