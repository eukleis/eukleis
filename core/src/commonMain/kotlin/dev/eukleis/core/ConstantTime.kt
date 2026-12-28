// Java code finds the public functions of core on one class, Bytes.
@file:JvmName("Bytes")
@file:JvmMultifileClass

package dev.eukleis.core

import kotlin.jvm.JvmMultifileClass
import kotlin.jvm.JvmName
import kotlin.jvm.JvmSynthetic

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

/**
 * [ifOne] when [choice] is 1 and [ifZero] when it is 0, without a branch that tells the two apart.
 *
 * Throws an [IllegalArgumentException] for any other [choice].
 */
@InternalEukleisApi
@JvmSynthetic
public fun constantTimeSelect(choice: Int, ifOne: Int, ifZero: Int): Int {
    // One comparison covers 0 and 1. Two comparisons would branch on which of them the choice is.
    require((choice and 1.inv()) == 0) { "a choice is 0 or 1" }
    // -1 for the choice 1, and 0 for the choice 0.
    val mask = -choice
    return ifZero xor (mask and (ifOne xor ifZero))
}
