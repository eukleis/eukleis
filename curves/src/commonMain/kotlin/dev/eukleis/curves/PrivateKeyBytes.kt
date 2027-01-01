package dev.eukleis.curves

import dev.eukleis.curves.modular.BYTES

/**
 * A copy of [bytes], which the caller cannot change or overwrite. Throws an
 * [IllegalArgumentException] unless they have the size of a private key, which is the same on every
 * curve.
 */
internal fun copyOfPrivateKey(bytes: ByteArray): ByteArray {
    // Before the copy, because an array of another size can hold a key too, with a 0 before it.
    require(bytes.size == BYTES) { "a private key has $BYTES bytes, not ${bytes.size}" }
    return bytes.copyOf()
}
