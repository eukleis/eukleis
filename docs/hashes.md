# `hashes`

This page covers SHA-256 and HMAC-SHA256. HKDF-SHA256 has no code yet.

```kotlin
import dev.eukleis.core.equalBytes
import dev.eukleis.hashes.HmacSha256
import dev.eukleis.hashes.Sha256
import dev.eukleis.hashes.hmacSha256
import dev.eukleis.hashes.sha256

val digest = sha256(message)       // 32 bytes
val tag = hmacSha256(key, message) // 32 bytes

// A message that arrives in parts
val digestOfParts = Sha256().update(header).update(body).digest()
val tagOfParts = HmacSha256(key).update(header).update(body).digest()

// A tag that another party sent
val isValid = equalBytes(receivedTag, tag)
```

Java code calls the two functions as static methods of `dev.eukleis.hashes.Hashes`, such as `Hashes.sha256(message)`.

An object of `Sha256` or `HmacSha256` takes one message. After `digest()`, each further call throws an `IllegalStateException`. `copy()` makes a second object that holds the message so far, for messages that start with the same bytes.

## Speed

On the JVM, `java.security.MessageDigest` is several times faster than `sha256`. The JDK uses the SHA-256 instructions of the processor, and Kotlin code has no access to them. Both give the same digest.

| Measured on an Apple M5 Pro with JDK 21 | 256 KiB | 32 bytes |
|---|---|---|
| `sha256` | 440 MB/s | 164 ns |
| `MessageDigest` | about 3,000 MB/s | 41 ns |
| `MessageDigest` with those instructions switched off | 395 MB/s | 219 ns |

If you hash large data on the JVM, use `MessageDigest`.
