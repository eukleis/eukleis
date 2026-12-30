@file:OptIn(ExperimentalForeignApi::class)

package dev.eukleis.ciphers

import dev.eukleis.ciphers.leftovers.eukleis_leave_secret
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.cinterop.ExperimentalForeignApi

/** Without these tests, [leftoversOf] could find nothing at all, and the tests that use it would pass. */
class LeftoversTest {
    private val secret = Buffer(16)

    @Test
    fun aSecretIsFound() {
        val leftovers = leftoversOf(secret) { eukleis_leave_secret(secret.start) }

        // The function leaves it in 16 registers and in 8 KiB of the stack. Kotlin's own code runs after
        // it, and overwrites the first part of the stack and maybe some registers.
        assertTrue(leftovers.registers.size >= 8, "$leftovers")
        assertEquals(emptySet(), (32..<512).toSet() - leftovers.stack)
    }

    @Test
    fun nothingIsFoundWithoutAFunction() {
        assertEquals(noLeftovers, leftoversOf(secret) {})
    }
}
