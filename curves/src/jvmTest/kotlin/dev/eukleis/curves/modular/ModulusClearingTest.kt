package dev.eukleis.curves.modular

import dev.eukleis.testkit.HeapDump
import java.math.BigInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class ModulusClearingTest {
    @Test
    fun subtractMultiplesLeavesNoDifference() {
        val m = BigInteger("fffffffffffffffffffffffffffffffebaaedce6af48a03bbfd25e8cd0364141", 16)
        val modulus = Modulus(m.toString(16), shift = 0)
        // Below m, so it stays as it is, and the difference is in no other array.
        val x = BigInteger("07".repeat(32), 16)
        val number = limbsOf(x).toIntArray()

        val heap = HeapDump.after { modulus.subtractMultiples(number) }

        assertEquals(limbsOf(x), number.toList())
        val difference = limbsOf(x - m + BigInteger.ONE.shiftLeft(256))
        assertFalse(difference in heap.intArrays(LIMBS), "the heap holds the difference")
    }
}

/** The limbs of [number], which is below 2^260. */
internal fun limbsOf(number: BigInteger): List<Int> = List(LIMBS) { number.shiftRight(it * LIMB_BITS).toInt() and LIMB_MASK }
