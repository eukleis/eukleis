package dev.eukleis.curves.modular

import dev.eukleis.curves.secp256k1.Scalar
import dev.eukleis.testkit.HeapDump
import java.math.BigInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

// The local arrays of the functions. All classes of numbers share them, so one class is enough here.
class ModularIntegerClearingTest {
    private val n = BigInteger("fffffffffffffffffffffffffffffffebaaedce6af48a03bbfd25e8cd0364141", 16)
    private val bytes = ByteArray(32) { 7 }
    private val scalar = checkNotNull(Scalar.fromBytes(bytes))

    @Test
    fun setToInverseLeavesNoPowerOfTheNumber() {
        val inverse = Scalar()

        val heap = HeapDump.after { inverse.setToInverse(scalar) }

        val arrays = heap.intArrays(LIMBS)
        assertEquals(1, arrays.count { it == scalar.limbs.toList() }, "arrays with the number, one of them its own")
        val power = Scalar().also { it.setTo(scalar) }
        val powersOnTheHeap = (2..15).filter {
            power.setToProduct(power, scalar)
            power.limbs.toList() in arrays
        }
        assertEquals(emptyList(), powersOnTheHeap)
    }

    @Test
    fun toBytesLeavesNoLimbsOfTheNumber() {
        val heap = HeapDump.after { scalar.toBytes() }

        // The object itself holds the number in the Montgomery form.
        assertFalse(limbsOf(BigInteger(1, bytes)) in heap.intArrays(LIMBS), "the heap holds the number")
    }

    @Test
    fun isZeroLeavesNoRemainder() {
        // The limbs of an object can hold a number of n or more, and isZero computes its remainder.
        val remainder = BigInteger(1, bytes)
        val number = Scalar().also { limbsOf(remainder + n).toIntArray().copyInto(it.limbs) }

        val heap = HeapDump.after { assertEquals(0, number.isZero()) }

        assertFalse(limbsOf(remainder) in heap.intArrays(LIMBS), "the heap holds the remainder")
    }
}
