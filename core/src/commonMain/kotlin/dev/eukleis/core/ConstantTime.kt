// Java code finds the public functions of core on one class, Bytes.
@file:JvmName("Bytes")
@file:JvmMultifileClass

package dev.eukleis.core

import kotlin.jvm.JvmMultifileClass
import kotlin.jvm.JvmName

/**
 * Whether [a] and [b] hold the same bytes.
 *
 * For arrays of the same length, the running time depends only on that length and not on where
 * the arrays differ. Use it to compare authentication tags and other secrets. Arrays of different
 * lengths are unequal, and the function says so at once: a length is not a secret.
 */
public fun equalBytes(a: ByteArray, b: ByteArray): Boolean {
    if (a.size != b.size) return false
    var difference = 0
    for (index in a.indices) {
        difference = difference or (a[index].toInt() xor b[index].toInt())
    }
    return difference == 0
}
