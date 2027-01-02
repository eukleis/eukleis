@file:OptIn(ExperimentalForeignApi::class)

package dev.eukleis.hashes.sha2

import dev.eukleis.hashes.Sha256
import dev.eukleis.hashes.internal.sha256.eukleis_sha256_compress
import dev.eukleis.hashes.internal.sha256.eukleis_sha256_digest
import dev.eukleis.hashes.internal.sha256.eukleis_sha256_is_available
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.refTo

// Asked once. On x64, a virtual machine stops at this question, and that takes longer than a digest.
internal actual val hardwareSha256: HardwareSha256? = if (eukleis_sha256_is_available() != 0) Sha256Instructions else null

internal actual fun platformSha256(firstBytes: Int): Sha256Algorithm? = null

/** The functions of `sha256.def`, which call the C code in `sha256.h`. */
private object Sha256Instructions : HardwareSha256 {
    override fun compress(state: IntArray, data: ByteArray, offset: Int, blocks: Int) {
        eukleis_sha256_compress(state.refTo(0), data.refTo(0), offset, blocks)
    }

    override fun digest(data: ByteArray): ByteArray {
        val digest = ByteArray(Sha256.OUTPUT_SIZE)
        // An empty array has no first byte, and refTo throws for it.
        eukleis_sha256_digest(if (data.isEmpty()) null else data.refTo(0), data.size, digest.refTo(0))
        return digest
    }
}
