package dev.eukleis.ciphers.aes

import dev.eukleis.ciphers.aesGcm
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Compares the C code with [AesGcm]. [Aes256GcmTest][dev.eukleis.ciphers.Aes256GcmTest] runs it with the published messages. */
class HardwareAesGcmTest : FastAesGcmTest(::instructions) {
    // The Kotlin code gives the same results, only slower. So no test of a result notices which one runs.
    @Test
    fun aes256GcmUsesTheInstructions() {
        val key = ByteArray(32)
        assertEquals(instructions(key)::class, aesGcm(key)::class)
    }
}

// Every processor that runs these tests has the instructions. If this fails, the check for them is wrong.
private fun instructions(key: ByteArray) = assertNotNull(hardwareAesGcm(key))
