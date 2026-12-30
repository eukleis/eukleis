package dev.eukleis.core

import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(InternalEukleisApi::class)
class MaskTest {
    @Test
    fun theMaskHasAllBitsForOneAndNoneForZero() {
        assertEquals(-1, maskOf(1))
        assertEquals(0, maskOf(0))
    }
}
