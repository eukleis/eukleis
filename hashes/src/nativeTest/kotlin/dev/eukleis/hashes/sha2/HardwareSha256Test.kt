@file:OptIn(ExperimentalForeignApi::class, ExperimentalNativeApi::class)

package dev.eukleis.hashes.sha2

import dev.eukleis.hashes.Sha256
import dev.eukleis.hashes.sha256
import kotlin.experimental.ExperimentalNativeApi
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.refTo
import kotlinx.cinterop.toKString
import platform.posix.fclose
import platform.posix.fgets
import platform.posix.fopen

/**
 * Compares the C code with the Kotlin code. [Sha256Test][dev.eukleis.hashes.Sha256Test] runs it with the published messages.
 *
 * A processor of a computer with Linux can have no instructions. The tests compare the Kotlin code with itself there.
 */
class HardwareSha256Test : FastSha256Test({ BlockwiseSha256(hardwareSha256) }) {
    // The Kotlin code gives the same results, only slower. So no test of a result notices which one runs.
    @Test
    fun theInstructionsAreUsedWhenTheProcessorHasThem() {
        assertEquals(processorHasInstructions(), hardwareSha256 != null)
        assertSame(hardwareSha256, BlockwiseSha256().hardware)
    }

    @Test
    fun oneCallMatchesForEveryLength() {
        val instructions = hardwareSha256 ?: return
        val bytes = Random(6).nextBytes(300)
        for (size in 0..bytes.size) {
            val message = bytes.copyOf(size)
            val expected = Sha256(BlockwiseSha256(hardware = null)).update(message).digest()
            assertContentEquals(expected, instructions.digest(message), "$size bytes")
        }
    }

    // The number of bits does not fit into 32 bits from 512 MiB on. The C code counts them for one call,
    // and the Kotlin code for the parts.
    @Test
    fun oneCallMatchesForAMessageOf512MiB() {
        val message = ByteArray(1 shl 29)
        val parts = Sha256().update(message, 0, 1000).update(message, 1000)
        assertContentEquals(parts.digest(), sha256(message))
    }
}

/** What the system says. Linux lists the instructions in a file, and every 64-bit processor of Apple has them. */
private fun processorHasInstructions(): Boolean {
    if (Platform.osFamily != OsFamily.LINUX) return true
    val name = if (Platform.cpuArchitecture == CpuArchitecture.X64) "sha_ni" else "sha2"
    val file = checkNotNull(fopen("/proc/cpuinfo", "r")) { "the file about the processor is missing" }
    try {
        // Longer than any line of the file.
        val line = ByteArray(16_384)
        return generateSequence { fgets(line.refTo(0), line.size, file)?.toKString() }.any { name in it.trim().split(' ') }
    } finally {
        fclose(file)
    }
}
