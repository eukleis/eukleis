# `hashes`

This page covers SHA-256, SHA-512, SHA-3, SHAKE, Keccak-256, HMAC-SHA256 and HKDF-SHA256.

```kotlin
import dev.eukleis.core.equalBytes
import dev.eukleis.hashes.HmacSha256
import dev.eukleis.hashes.Sha256
import dev.eukleis.hashes.hkdfSha256
import dev.eukleis.hashes.hmacSha256
import dev.eukleis.hashes.sha256
import dev.eukleis.hashes.sha512

val digest = sha256(message)       // 32 bytes
val longDigest = sha512(message)   // 64 bytes
val tag = hmacSha256(key, message) // 32 bytes

// A message that arrives in parts
val digestOfParts = Sha256().update(header).update(body).digest()
val tagOfParts = HmacSha256(key).update(header).update(body).digest()

// A tag that another party sent
val isValid = equalBytes(receivedTag, tag)

// A key of 32 bytes from the shared secret of a key exchange
val encryptionKey = hkdfSha256(sharedSecret, salt, "my protocol encryption".encodeToByteArray(), 32)
```

Java code calls the functions as static methods of `dev.eukleis.hashes.Hashes`, such as `Hashes.sha256(message)`.

An object of `Sha256`, `Sha512` or `HmacSha256` takes one message. After `digest()`, each further call throws an `IllegalStateException`. `copy()` makes a second object that holds the message so far, for messages that start with the same bytes.

## SHA-3, SHAKE and Keccak-256

```kotlin
import dev.eukleis.hashes.Sha3_256
import dev.eukleis.hashes.Shake256
import dev.eukleis.hashes.keccak256
import dev.eukleis.hashes.sha3_256
import dev.eukleis.hashes.shake256

val digest = sha3_256(message)         // 32 bytes
val ethereumDigest = keccak256(message) // 32 bytes
val output = shake256(message, 100)    // as many bytes as you ask for

// A message that arrives in parts
val digestOfParts = Sha3_256().update(header).update(body).digest()

// Output in parts
val shake = Shake256().update(header).update(body)
val first = shake.squeeze(32)
val second = shake.digest(32)
```

SHA-3 has four sizes: `sha3_224`, `sha3_256`, `sha3_384` and `sha3_512`. The number is the length of the digest in bits. Each function has a class with the same name for messages in parts, such as `Sha3_256`. Its objects work like those of `Sha256`.

**Ethereum uses Keccak-256, and not SHA3-256.** The two differ in the padding of the message, so they give different digests. Solidity calls the function `keccak256` too.

SHAKE128 and SHAKE256 have an output of any length. The number is the security strength in bits that the function is made for, and not a length. For that strength against collisions, the output needs twice as many bits: 32 bytes for SHAKE128 and 64 bytes for SHAKE256. **A shorter output is the start of a longer one**, so two outputs of the same message are not independent. To get independent outputs, put the use or the length into the message.

`squeeze` returns the next bytes of the output, and you can call it again. Its first call ends the message. `digest` returns the next bytes too, and then ends the object and overwrites its state. So read the last bytes with `digest`.

## Deriving keys with HKDF

`hkdfSha256` derives keys from a secret that is not uniformly random, such as the shared secret of a key exchange. The third argument names the use of the result, so give each key that you derive its own value there. Pass null when there is no salt. The result can have up to 8,160 bytes.

`hkdfSha256Extract` and `hkdfSha256Expand` are the two steps of `hkdfSha256`, for protocols that call them on their own, such as TLS 1.3.

HKDF does not make a password hard to guess. A password needs a password hash, and Eukleis has none.

## Which code computes SHA-256

Many processors have instructions for SHA-256. `sha256` and `Sha256` use them where they can:

- **macOS, iOS and Linux:** C code of Eukleis uses the instructions. On Linux, a processor without them gets the Kotlin code.
- **JVM:** `java.security.MessageDigest` of the JDK computes the digest. HotSpot, the usual JVM, uses the instructions for it. Eukleis takes the code from the provider `SUN`, and not from a provider that the application installed.
- **Android 11 and later:** `MessageDigest` of the system computes the digest when the message has 1 KiB or more. For an object of `Sha256`, the first part that is not empty decides, because the object does not know how much follows. A call of the system takes longer than the Kotlin code takes for a few hundred bytes.
- **Android 10 and earlier, JS and Wasm:** Kotlin code.

The digests are the same everywhere.

**HMAC-SHA256 and HKDF-SHA256 never use `MessageDigest`.** Its object can keep the last block of 64 bytes in memory, and in HMAC that block can be the key. So both stay on Kotlin code on the JVM and on Android. On macOS, iOS and Linux they use the instructions.

The other functions of this page are Kotlin code on every target.

## Speed

`sha256` on an Apple M5 Pro, a virtual Apple M1, an Intel Xeon at 2.10 GHz and an Arm Neoverse N2, next to the Kotlin code that runs without the instructions:

| | 256 KiB | 1 KiB | 32 bytes |
|---|---|---|---|
| macOS on the M5 Pro, SHA-256 instructions | 3,300 MB/s | 398 ns | 90 ns |
| macOS on the M5 Pro, Kotlin code | 470 MB/s | 2,410 ns | 215 ns |
| JVM on the M5 Pro, with JDK 21 | 3,260 MB/s | 334 ns | 41 ns |
| JVM on the M5 Pro, Kotlin code | 440 MB/s | 2,500 ns | 171 ns |
| macOS on the M1, SHA-256 instructions | 2,070 MB/s | 630 ns | 134 ns |
| macOS on the M1, Kotlin code | 260 MB/s | 4,150 ns | 356 ns |
| Linux x64, SHA-256 instructions | 1,520 MB/s | 850 ns | 174 ns |
| Linux x64, Kotlin code | 180 MB/s | 6,220 ns | 497 ns |
| Linux arm64, SHA-256 instructions | 1,750 MB/s | 820 ns | 245 ns |
| Linux arm64, Kotlin code | 130 MB/s | 8,410 ns | 734 ns |
| JVM on the Xeon, with JDK 21 | 1,490 MB/s | 790 ns | 110 ns |
| JVM on the Xeon, Kotlin code | 170 MB/s | 6,340 ns | 415 ns |
| Android 17 on the Neoverse | 2,160 MB/s | 940 ns | 403 ns |
| Android 17, Kotlin code | 220 MB/s | 5,090 ns | 395 ns |

The speed on iOS and on a phone with Android is not measured yet. The runtime of Android 17 ran on a server here, without a phone. Android 11 and 15 reach about the same speed for 256 KiB.

- **An object of `Sha256` takes longer on native targets.** On Linux x64 it needs 293 ns for 32 bytes, and `sha256` needs 174 ns. So call `sha256` when you have the whole message.
- **The first digest of a program takes longer on the JVM**, because the JDK has to load its providers. On the Xeon it takes about 34 ms, and took 13 ms with the Kotlin code.
- **On a processor without the instructions**, the JDK is about as fast as the Kotlin code.
- **HMAC-SHA256 gains less.** For a message of 32 bytes it is 1.4 to 1.8 times as fast with the instructions, and it has them on native targets only.

With the instructions, `sha256` is also faster than `sha512` and `sha3_256`. For 16 KiB on Linux x64, they reach 1,470, 260 and 290 MB/s.

Without them, it depends on the size. On an Apple M5 Pro, `sha512` and `sha3_256` hash 16 KiB faster than `sha256` does on Wasm, and slower on JS. JavaScript has no fast numbers of 64 bits, and both functions compute with those. For 32 bytes, `sha256` is the fastest of the three on both. Each function computes one block for such a message, and the block of `sha256` takes the least time. `keccak256` does the same work as `sha3_256`.

| Measured on an Apple M5 Pro | `sha512`, 16 KiB | `sha512`, 64 bytes | `sha3_256`, 16 KiB | `sha3_256`, 64 bytes |
|---|---|---|---|---|
| JVM, with JDK 21 | 660 MB/s | 215 ns | 820 MB/s | 189 ns |
| macOS | 710 MB/s | 265 ns | 770 MB/s | 253 ns |
| Wasm, with Node.js 24 | 470 MB/s | 418 ns | 650 MB/s | 388 ns |
| JS, with Node.js 24 | 200 MB/s | 1,000 ns | 270 MB/s | 1,010 ns |

`MessageDigest` has SHA-512 and SHA3-256 too. On the M5 Pro with JDK 21, it reaches 1,900 MB/s and 78 ns for SHA-512, and 1,100 MB/s and 128 ns for SHA3-256. `sha512` and `sha3_256` do not use it. If you hash large data with them on the JVM, use `MessageDigest`. It has no Keccak-256.
