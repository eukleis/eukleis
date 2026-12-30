package dev.eukleis.ciphers.aes

import dev.eukleis.ciphers.AeadAlgorithm

/**
 * The same algorithm as [AesGcm], computed with the AES instructions of the processor. Null when
 * the processor has none, or when Kotlin cannot use them without a risk for the key.
 *
 * Only Kotlin/Native has it, because it can call C. The other targets always get null:
 *
 * - On the JVM, the cipher of the JDK can use the instructions. HotSpot does so once its second
 *   compiler, C2, has compiled that cipher. Until then the JDK 21 reads tables, at places that
 *   depend on the key. Android has another runtime and another cipher, but the same artifact.
 * - Browsers have them in `crypto.subtle`, which returns a promise, and `encrypt` returns bytes.
 *
 * @param key 32 bytes. The object does not keep the array.
 */
internal expect fun hardwareAesGcm(nonceSize: Int, key: ByteArray): AeadAlgorithm?
