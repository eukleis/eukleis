package dev.eukleis.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

@OptIn(InternalEukleisApi::class)
class ConstantTimeSelectTest {
    @Test
    fun returnsTheFirstValueForOneAndTheSecondForZero() {
        val values = intArrayOf(0, 1, -1, Int.MIN_VALUE, Int.MAX_VALUE, 0x55555555, 0x55555555.inv(), 0x12345678)

        for (first in values) {
            for (second in values) {
                assertEquals(first, constantTimeSelect(1, first, second), "choice 1 of $first and $second")
                assertEquals(second, constantTimeSelect(0, first, second), "choice 0 of $first and $second")
            }
        }
    }

    @Test
    fun rejectsAChoiceThatIsNotZeroOrOne() {
        for (choice in listOf(2, 3, -1, -2, Int.MIN_VALUE, Int.MAX_VALUE)) {
            val error = assertFailsWith<IllegalArgumentException>("choice $choice") { constantTimeSelect(choice, 1, 2) }

            assertEquals("a choice is 0 or 1", error.message, "choice $choice")
        }
    }
}
