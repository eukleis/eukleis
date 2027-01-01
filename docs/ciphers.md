# `ciphers`

The module has three ciphers with the same functions: XChaCha20-Poly1305, ChaCha20-Poly1305 and AES-256-GCM.

```kotlin
import dev.eukleis.ciphers.InvalidCiphertextException
import dev.eukleis.ciphers.XChaCha20Poly1305
import dev.eukleis.core.randomBytes

val key = randomBytes(XChaCha20Poly1305.KEY_SIZE)              // 32 bytes
val cipher = XChaCha20Poly1305(key)

val nonce = randomBytes(XChaCha20Poly1305.NONCE_SIZE)          // 24 bytes, new for each message
val ciphertext = cipher.encrypt(plaintext = message, nonce = nonce, associatedData = header)

// The other party has the key, and gets the nonce, the ciphertext and the header.
try {
    val decrypted = cipher.decrypt(ciphertext = ciphertext, nonce = nonce, associatedData = header)
} catch (e: InvalidCiphertextException) {
    // Forged or damaged, or not encrypted with this key
}
```

A cipher encrypts a message and makes a tag. The tag shows the receiver that nobody changed the message, the nonce or the associated data. The associated data is optional. It travels unencrypted, such as a header that a server on the way has to read.

The ciphertext has the encrypted bytes and then the tag, so it is 16 bytes longer than the message. It holds neither the nonce nor the associated data. Send both along with it. Neither is secret.

## Which cipher to use

| | Key | Nonce | Random nonces |
|---|---|---|---|
| `XChaCha20Poly1305` | 32 bytes | 24 bytes | for any number of messages |
| `ChaCha20Poly1305` | 32 bytes | 12 bytes | for at most 2^32 messages under one key |
| `Aes256Gcm` | 32 bytes | 12 bytes, or a range of sizes | for at most 2^32 messages under one key |

Use `XChaCha20Poly1305` unless a protocol prescribes another cipher. `ChaCha20Poly1305` is the cipher of RFC 8439, and `Aes256Gcm` the one of NIST SP 800-38D. TLS 1.3 uses both, and makes each nonce from the number of the message.

`Aes256Gcm` takes only keys of 32 bytes and tags of 16 bytes. Its nonces have 12 bytes, as NIST recommends. If the other party uses longer ones, pass the range of their sizes, which cannot start below 12: `Aes256Gcm(key, nonceSizes = 12..16)` takes nonces of 12 to 16 bytes. A longer nonce does not allow more messages. Once a nonce has more than 12 bytes, NIST's limit of 2^32 covers all messages under the key, also when the nonces come from a counter.

On native targets, `Aes256Gcm` uses the AES instructions of the processor. On the JVM, JS and Wasm it is the slowest of the three. [AES-256-GCM](#aes-256-gcm) says why, and which ciphers of the platforms are faster.

A password is not a key. It needs a password hash, and Eukleis has none. The shared secret of a key exchange is not a key either. Pass it to `hkdfSha256` of `hashes` first.

## One nonce, one message

Two messages under one key and one nonce break every cipher here. An attacker who sees them learns the XOR of the two messages and can forge others. With AES-256-GCM, the attacker can then change every other message under that key too, whatever its nonce is. So `encrypt` remembers each nonce it got and throws an `IllegalStateException` for one that comes again. It does so for the same message too, and when two threads pass one nonce at the same time.

An object knows only its own nonces. It cannot notice these mistakes:

- **A second object with the same key** starts without any nonces, also after a restart of the program. Keep one object for each key. If the nonces come from a counter, store the next value before you encrypt under the current one. After a restart, start from the stored value. A crash then skips a value and never repeats one.
- **Two parties with one key** that both count from 0 use the same nonces. Give each direction its own key, or let the parties count in different ranges. `decrypt` does not remember the nonces that it gets.

An object keeps each nonce for as long as it lives. On a 64-bit JVM that takes about 90 to 130 bytes for each message, so a million messages take 90 to 130 MB. The cipher, the garbage collector and the size of the heap decide how much it is. Nonces of more than 24 bytes take more, such as about 380 bytes for each message with nonces of 300 bytes. Before that grows too large, change to a new key and a new object. A new object with the old key would forget the nonces.

## What the ciphers refuse

| Mistake | Exception |
|---|---|
| a key that does not have 32 bytes | `IllegalArgumentException` from the constructor |
| a range of nonce sizes that is empty or starts below 12 | `IllegalArgumentException` from the constructor of `Aes256Gcm` |
| a nonce of the wrong size in `encrypt` | `IllegalArgumentException` |
| a nonce that `encrypt` of this object got before | `IllegalStateException` |
| a wrong key, nonce or header, or a changed ciphertext in `decrypt` | `InvalidCiphertextException` |
| a nonce of the wrong size, or fewer than 16 bytes of ciphertext in `decrypt` | `InvalidCiphertextException` |

`decrypt` compares the whole tag before it decrypts, in a time that does not depend on where the tags differ. When the tag is wrong, it returns no part of the message.

All arguments are byte arrays, so the compiler accepts them in a wrong order. Name them, as in the example above. Java has no named arguments, so check the order there. `encrypt` cannot notice these mistakes:

- **Another array is in the place of the nonce, and has the size of a nonce.** A message there becomes the nonce, which you send unencrypted. Associated data there can be the same for two messages, and then the nonce repeats. For an array of any other size, `encrypt` throws. So give `Aes256Gcm` no wider range of sizes than the other party needs.
- **The message and the associated data change places.** `encrypt` then encrypts the associated data, and the result does not hold the message.

`decrypt` does not notice an old message that arrives a second time. If that matters, put a number into each message or its associated data, and check it.

## Speed

`encrypt` of `ChaCha20Poly1305`, on an Apple M5 Pro with JDK 21 and Node 24:

| | 256 KiB | 64 bytes |
|---|---|---|
| JVM | 730 MB/s | 280 ns |
| JS | 620 MB/s | 910 ns |
| Wasm | 400 MB/s | 580 ns |

On macOS, iOS and Linux, the cipher uses the vectors of the processor (SIMD) to compute 8 blocks of ChaCha20 at once. The M5 Pro with macOS, and an Intel Xeon and an Arm Neoverse N2 with Linux, next to the Kotlin code that ran there before:

| | 256 KiB | 64 bytes |
|---|---|---|
| macOS, with NEON | 1,620 MB/s | 370 ns |
| macOS, Kotlin code | 690 MB/s | 470 ns |
| Linux x64, with AVX2 | 1,270 MB/s | 520 ns |
| Linux x64, Kotlin code | 350 MB/s | 710 ns |
| Linux arm64, with NEON | 610 MB/s | 1,170 ns |
| Linux arm64, Kotlin code | 210 MB/s | 1,800 ns |

An x64 processor without AVX2 uses SSE2, which is slower than AVX2. The speed on iOS is not measured yet.

The `benchmarks` module measures both sizes. [Benchmarks](building.md#benchmarks) says how to run it.

`decrypt` takes about as long. Only for 64 bytes on macOS it takes longer, 460 ns. `XChaCha20Poly1305` needs 90 to 400 ns more for each message, because it derives a second key.

On Wasm, a compiler option of the application brings the 580 ns down to about 390 ns. [Speed on Wasm](curves.md#speed-on-wasm) describes it and what it costs.

On the JVM, the cipher of the JDK, `Cipher.getInstance("ChaCha20-Poly1305")`, is 1.9 times as fast for large messages: 1,370 MB/s for 256 KiB. The JDK has machine code of its own for this processor. With that code switched off, it reaches 520 MB/s. If you encrypt large data on the JVM, use the cipher of the JDK. It has no XChaCha20-Poly1305.

`ChaCha20Poly1305` does not call that cipher itself. For 64 bytes, the one of the JDK takes 3 times as long on the Xeon. It also makes its own copies of the key, and Eukleis cannot overwrite those.

### AES-256-GCM

On macOS, iOS and Linux, `Aes256Gcm` uses the AES instructions of the processor. The same three computers, and the Kotlin code that runs where a processor has no such instructions:

| | 256 KiB | 64 bytes | New object |
|---|---|---|---|
| macOS, AES instructions | 3,190 MB/s | 260 ns | 0.3 µs |
| Linux x64, AES instructions | 2,690 MB/s | 300 ns | 0.2 µs |
| Linux arm64, AES instructions | 1,080 MB/s | 870 ns | 0.7 µs |
| Linux x64, Kotlin code | 113 MB/s | 1,110 ns | 1.8 µs |

The speed on iOS is not measured yet.

On the other targets it is Kotlin code. On the M5 Pro:

| | 256 KiB | 64 bytes | New object |
|---|---|---|---|
| JVM | 200 MB/s | 620 ns | 1.0 µs |
| JS | 60 MB/s | 2,250 ns | 2.5 µs |
| Wasm | 110 MB/s | 1,220 ns | 4.4 µs |

A new object computes the round keys of AES once. So keep the object for the next message under the same key, which the check of the nonces needs too.

AES replaces each byte by another one, and software often looks it up in a table. The time of a lookup can tell other programs on the computer something about the key. `Aes256Gcm` has no table. The AES instructions need none. The Kotlin code computes the bytes with logic operations, for four blocks at once and on JS for two. It computes the hash of GCM without a table too.

No branch and no memory address in `Aes256Gcm` depends on the key or on the bytes of a message. One thing shows: whether the tag was right in `decrypt`. The source code was checked for this, in Kotlin and in C. So was the machine code of the Kotlin code for macOS, and of the C code for Linux on x64 and arm64. CI [checks the machine code](building.md#secrets-in-the-machine-code) of both for Linux on x64 and arm64 after each change. [SECURITY.md](../SECURITY.md#timing) says what was checked for the JVM, JS and Wasm. In the Kotlin code, the hash multiplies secret numbers, so its time can depend on them where the processor does not multiply in constant time. [BearSSL's list of processors](https://www.bearssl.org/ctmul.html) has no answer for 64-bit ARM.

#### Why the JVM does not use the AES instructions

Kotlin code cannot use the instructions itself. On native targets, `Aes256Gcm` calls a small piece of C for them. On the JVM, the cipher of the JDK has them: `Cipher.getInstance("AES/GCM/NoPadding")` encrypts 256 KiB at 5,240 MB/s on the M5 Pro, which is 26 times as fast as `Aes256Gcm`.

`Aes256Gcm` does not call that cipher, because it is not safe from the start. HotSpot, the usual JVM, first runs the Java code of the JDK, and compiles it after many calls. Only its second compiler, C2, puts in the AES instructions. Until then, AES in JDK 21 reads tables at places that depend on the key. On a processor without the instructions, it always does.

Use the cipher of the JDK for large data when no other program on the computer can measure such times, or when they do not matter to you. Its result has the same bytes as the one of `Aes256Gcm`, so the two parties can use different ones.

On Android, the same call gives another cipher, normally the one of [Conscrypt](https://github.com/google/conscrypt), which comes with the system and calls the C library BoringSSL. So the reason above does not apply there. `Aes256Gcm` is still Kotlin code on Android, because Android apps use the same artifact as other JVM programs. Nobody has measured the two ciphers there.

Browsers and Node have AES-GCM in `crypto.subtle`. It returns a promise, and `encrypt` returns the result itself, so `Aes256Gcm` cannot call it. Use it for large data on JS and Wasm.
