# `core`

`core` has four functions for users of the library:

```kotlin
import dev.eukleis.core.bytesToHex
import dev.eukleis.core.equalBytes
import dev.eukleis.core.hexToBytes
import dev.eukleis.core.randomBytes

val key = randomBytes()      // 32 bytes
val nonce = randomBytes(12)
val text = bytesToHex(key)   // 64 lowercase hex digits
check(equalBytes(hexToBytes(text), key))
```

Java code calls them as static methods of `dev.eukleis.core.Bytes`, such as `Bytes.randomBytes()` and `Bytes.bytesToHex(key)`.

| Function | Behaviour |
|---|---|
| `randomBytes(size)` | Bytes from the secure random source of the platform. It throws an `IllegalStateException` when the platform lacks that source or the source fails, and Eukleis puts no other source in its place. |
| `equalBytes(a, b)` | Whether two arrays hold the same bytes. For arrays of one length, the running time does not depend on where they differ. |
| `bytesToHex(bytes)` | Lowercase hex digits. It uses no branch and no table lookup that depends on the bytes. |
| `hexToBytes(hex)` | The bytes for hex digits of either case. It rejects an odd number of characters and any character that is not a hex digit, and its error message gives the position of that character, not the text. |

## Random sources

`randomBytes` reads from one source on each platform:

| Platform | Source |
|---|---|
| JVM and Android | `java.security.SecureRandom` |
| iOS and macOS | `SecRandomCopyBytes` |
| Linux | the `getrandom` system call, which needs Linux 3.17 or newer |
| JS and Wasm, in a browser or in Node.js | `crypto.getRandomValues`, in requests of at most 65,536 bytes. Node.js has `crypto` as a global from version 19 on. |

On the JVM, `SecureRandom` picks the generator from the security configuration of the JVM. The JDK has two fallbacks of its own that `randomBytes` cannot see. With no provider that has a generator, the JDK uses its built-in SHA1PRNG. When it cannot read the configured entropy source, it seeds from thread timing. Both take a changed configuration: a removed provider, or an entropy source that does not exist.

## Internal helpers

The other public declarations of `core` carry `@InternalEukleisApi`: reads and writes of big-endian and little-endian numbers, and masks that select between two numbers without a branch. They exist for the other Eukleis modules and can change in any release. Kotlin code that calls one does not compile unless it opts in to `InternalEukleisApi`. Java source code that calls one does not compile.
