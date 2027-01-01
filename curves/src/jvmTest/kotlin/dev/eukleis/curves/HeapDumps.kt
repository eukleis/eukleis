package dev.eukleis.curves

import dev.eukleis.curves.modular.DIGITS
import dev.eukleis.curves.modular.LARGEST_DIGIT
import dev.eukleis.curves.modular.LIMBS
import dev.eukleis.curves.modular.LIMB_BITS
import dev.eukleis.testkit.HeapDump
import java.math.BigInteger

/** The heap after each of two calls of [function]. */
internal fun heapsAfter(function: () -> Unit): List<HeapDump> = List(2) { HeapDump.after(function) }

/**
 * The values mod [p] of all arrays that can be the limbs of a number, also of a scalar, and that
 * every call left. The JDK generates classes while the tests run, with arrays of the same size.
 * These differ from call to call.
 */
internal fun List<HeapDump>.numbersMod(p: BigInteger): Set<BigInteger> = map { heap ->
    heap.intArrays(LIMBS).map { limbs ->
        limbs.foldRight(BigInteger.ZERO) { limb, higher -> higher.shiftLeft(LIMB_BITS) + limb.toBigInteger() }.mod(p)
    }.toSet()
}.reduce(Set<BigInteger>::intersect)

/** The arrays of signed digits, which a multiplication makes from its scalar. */
internal fun HeapDump.digits(): List<List<Int>> =
    // Other code in the JVM can leave arrays of the same size with other numbers.
    intArrays(DIGITS).filter { digits -> digits.all { it in 1 - LARGEST_DIGIT..LARGEST_DIGIT } }
