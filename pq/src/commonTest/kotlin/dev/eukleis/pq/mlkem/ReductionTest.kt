package dev.eukleis.pq.mlkem

import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReductionTest {
    // All numbers would take too long on JS. The result depends on the lowest 16 bits and, for the
    // bound, on the size. So these are all numbers near 0 and near both ends, and random ones.
    private val numbers = sequence {
        for (distance in 0..70_000) {
            yield(distance)
            yield(-distance)
            yield(LARGEST_PRODUCT - distance)
            yield(distance - LARGEST_PRODUCT)
        }
        val random = Random(1)
        repeat(200_000) { yield(random.nextInt(-LARGEST_PRODUCT, LARGEST_PRODUCT + 1)) }
    }

    @Test
    fun montgomeryReduceDividesByTwoToThe16() {
        for (number in numbers) {
            val result = montgomeryReduce(number)
            // result · 2^16 = number mod q
            assertEquals(number.mod(Q), (result.mod(Q) * 65536.mod(Q)).mod(Q), "$number")
            assertTrue(abs(result) <= abs(number) / 65536 + Q / 2 + 1, "$number gives $result")
        }
    }

    @Test
    fun canonicalIsTheRemainderForEveryNumberInItsRange() {
        for (number in -LARGEST_TO_REDUCE..LARGEST_TO_REDUCE) assertEquals(number.mod(Q), canonical(number), "$number")
    }
}
