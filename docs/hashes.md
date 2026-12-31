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

## Speed

On the JVM, `java.security.MessageDigest` is several times faster than `sha256`. The JDK uses the SHA-256 instructions of the processor, and Kotlin code has no access to them. Both give the same digest.

| Measured on an Apple M5 Pro with JDK 21 | 256 KiB | 32 bytes |
|---|---|---|
| `sha256` | 440 MB/s | 164 ns |
| `MessageDigest` | about 3,000 MB/s | 41 ns |
| `MessageDigest` with those instructions switched off | 395 MB/s | 219 ns |

If you hash large data on the JVM, use `MessageDigest`.

On an Apple M5 Pro, `sha512` and `sha3_256` hash 16 KiB faster than `sha256` does on the JVM, macOS and Wasm, and slower on JS. JavaScript has no fast numbers of 64 bits, and both functions compute with those. `keccak256` does the same work as `sha3_256`.

For 32 bytes, `sha256` is the fastest of the three on all four. Each function computes one block for such a message, and the block of `sha256` takes the least time.

| Measured on an Apple M5 Pro | `sha512`, 16 KiB | `sha512`, 64 bytes | `sha3_256`, 16 KiB | `sha3_256`, 64 bytes |
|---|---|---|---|---|
| JVM, with JDK 21 | 660 MB/s | 215 ns | 820 MB/s | 189 ns |
| macOS | 710 MB/s | 265 ns | 770 MB/s | 253 ns |
| Wasm, with Node.js 24 | 470 MB/s | 418 ns | 650 MB/s | 388 ns |
| JS, with Node.js 24 | 200 MB/s | 1,000 ns | 270 MB/s | 1,010 ns |

`MessageDigest` has both functions too. It reaches 1,900 MB/s and 78 ns for SHA-512, and 1,100 MB/s and 128 ns for SHA3-256. It has no Keccak-256.
