package dev.eukleis.testkit

import kotlin.test.Test
import kotlin.test.assertEquals

class HeapDumpTest {
    private val bytes = List(SIZE) { (it - 20).toByte() }
    private val chars = List(SIZE) { 'я' + it }
    private val ints = List(SIZE) { -50_000_017 * it }
    private val longs = List(SIZE) { Long.MIN_VALUE / 50 * it }

    // A test of clearing looks for an array that must not be there. So it would pass too if the
    // search missed every array of that type.
    @Test
    fun findsAnArrayOfEachTypeThatNoCodeCanReach() {
        val heap = HeapDump.after { makeArrays() }

        assertEquals(1, heap.byteArrays(SIZE).count { it == bytes }, "byte arrays")
        assertEquals(1, heap.charArrays(SIZE).count { it == chars }, "char arrays")
        assertEquals(1, heap.intArrays(SIZE).count { it == ints }, "int arrays")
        assertEquals(1, heap.longArrays(SIZE).count { it == longs }, "long arrays")
    }

    // A test can compare what two calls leave. An array of the first call that the second dump still
    // shows would count as one that both calls leave.
    @Test
    fun holdsNoArrayOfAnEarlierDump() {
        val first = HeapDump.after { makeArrays() }
        val second = HeapDump.after { }

        assertEquals(0, second.intArrays(SIZE).count { it == ints }, "arrays in the second dump")
        assertEquals(1, first.intArrays(SIZE).count { it == ints }, "arrays in the first dump")
    }

    private fun makeArrays(): List<Any> =
        listOf(bytes.toByteArray(), chars.toCharArray(), ints.toIntArray(), longs.toLongArray())

    private companion object {
        const val SIZE = 43
    }
}
