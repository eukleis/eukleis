package dev.eukleis.ciphers.aes

import dev.eukleis.ciphers.AeadAlgorithm

/**
 * The same algorithm as [AesGcm], computed with the AES instructions of the processor. Null when
 * Kotlin cannot use them without a risk for the key.
 *
 * - Kotlin/Native calls C. It gets null when the processor has no such instructions.
 * - From Android 11 on, the cipher of the system uses them. On a processor that has vectors instead,
 *   it has other code that reads no tables. Earlier versions get null.
 * - Another JVM always gets null. The cipher of the JDK can use the instructions. HotSpot does so
 *   once its second compiler, C2, has compiled that cipher. Until then the JDK 21 reads tables, at
 *   places that depend on the key.
 * - JS and Wasm always get null. Browsers have the instructions in `crypto.subtle`, which returns a
 *   promise, and `encrypt` returns bytes.
 *
 * @param key 32 bytes. The object does not keep the array.
 */
internal expect fun hardwareAesGcm(key: ByteArray): AeadAlgorithm?
