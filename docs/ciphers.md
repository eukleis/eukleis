# `ciphers`

This page covers XChaCha20-Poly1305 and ChaCha20-Poly1305. `Aes256Gcm` has the same functions and is only declared: its constructor throws a `NotImplementedError`.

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

Use `XChaCha20Poly1305` unless a protocol prescribes another cipher. `ChaCha20Poly1305` is the cipher of RFC 8439. TLS 1.3 uses it, and makes each nonce from the number of the message.

A password is not a key. It needs a password hash, and Eukleis has none. The shared secret of a key exchange is not a key either. Pass it to `hkdfSha256` of `hashes` first.

## One nonce, one message

Two messages under one key and one nonce break both ciphers. An attacker who sees them learns the XOR of the two messages and can forge others. So `encrypt` remembers each nonce it got and throws an `IllegalStateException` for one that comes again. It does so for the same message too, and when two threads pass one nonce at the same time.

An object knows only its own nonces. It cannot notice these mistakes:

- **A second object with the same key** starts without any nonces, also after a restart of the program. Keep one object for each key. If the nonces come from a counter, store the next value before you encrypt under the current one. After a restart, start from the stored value. A crash then skips a value and never repeats one.
- **Two parties with one key** that both count from 0 use the same nonces. Give each direction its own key, or let the parties count in different ranges. `decrypt` does not remember the nonces that it gets.

An object keeps each nonce for as long as it lives. On a 64-bit JVM that takes about 90 to 130 bytes for each message, so a million messages take 90 to 130 MB. The cipher, the garbage collector and the size of the heap decide how much it is. Before that grows too large, change to a new key and a new object. A new object with the old key would forget the nonces.

## What the ciphers refuse

| Mistake | Exception |
|---|---|
| a key that does not have 32 bytes | `IllegalArgumentException` from the constructor |
| a nonce of the wrong size in `encrypt` | `IllegalArgumentException` |
| a nonce that `encrypt` of this object got before | `IllegalStateException` |
| a wrong key, nonce or header, or a changed ciphertext in `decrypt` | `InvalidCiphertextException` |
| a nonce of the wrong size, or fewer than 16 bytes of ciphertext in `decrypt` | `InvalidCiphertextException` |

`decrypt` compares the whole tag before it decrypts, in a time that does not depend on where the tags differ. When the tag is wrong, it returns no part of the message.

All arguments are byte arrays, so the compiler accepts them in a wrong order. Name them, as in the example above. Java has no named arguments, so check the order there. `encrypt` cannot notice these mistakes:

- **Another array is in the place of the nonce, and has the size of a nonce.** A message there becomes the nonce, which you send unencrypted. Associated data there can be the same for two messages, and then the nonce repeats. For an array of any other size, `encrypt` throws.
- **The message and the associated data change places.** `encrypt` then encrypts the associated data, and the result does not hold the message.

`decrypt` does not notice an old message that arrives a second time. If that matters, put a number into each message or its associated data, and check it.

## Speed

`encrypt` of `ChaCha20Poly1305`, on an Apple M5 Pro with JDK 21 and Node 24:

| | 256 KiB | 64 bytes |
|---|---|---|
| JVM | 730 MB/s | 280 ns |
| macOS | 700 MB/s | 450 ns |
| JS | 620 MB/s | 910 ns |
| Wasm | 400 MB/s | 580 ns |

The `benchmarks` module measures both sizes. [Benchmarks](building.md#benchmarks) says how to run it.

`decrypt` takes about as long. `XChaCha20Poly1305` needs 90 to 210 ns more for each message, because it derives a second key.

On Wasm, a compiler option of the application brings the 580 ns down to about 390 ns. [Speed on Wasm](curves.md#speed-on-wasm) describes it and what it costs.

On the JVM, the cipher of the JDK, `Cipher.getInstance("ChaCha20-Poly1305")`, is 1.9 times as fast for large messages: 1,370 MB/s for 256 KiB. The JDK has machine code of its own for this processor. With that code switched off, it reaches 520 MB/s. If you encrypt large data on the JVM, use the cipher of the JDK. It has no XChaCha20-Poly1305.
