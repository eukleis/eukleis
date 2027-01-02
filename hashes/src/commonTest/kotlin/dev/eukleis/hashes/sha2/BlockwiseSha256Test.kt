package dev.eukleis.hashes.sha2

import dev.eukleis.hashes.Sha256
import dev.eukleis.hashes.sha256LongMsg
import dev.eukleis.hashes.sha256ShortMsg
import kotlin.test.Test
import kotlin.test.assertContentEquals

/**
 * The published messages with the Kotlin code. [Sha256] uses it only where a target or a processor has
 * nothing faster, so [Sha256Test][dev.eukleis.hashes.Sha256Test] does not run it on every target.
 */
class BlockwiseSha256Test {
    @Test
    fun digestsOfTheKotlinCodeMatchTheNistVectors() {
        for (file in listOf(sha256ShortMsg, sha256LongMsg)) {
            file.forEachCase { case ->
                val hash = Sha256(BlockwiseSha256(hardware = null)).update(case.bytes("Msg"), 0, case.int("Len") / 8)
                assertContentEquals(case.bytes("MD"), hash.digest())
            }
        }
    }
}
