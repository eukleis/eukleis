// Java code finds the functions of hashes on one class, Hashes.
@file:JvmName("Hashes")
@file:JvmMultifileClass

package dev.eukleis.hashes

import dev.eukleis.hashes.keccak.Sponge
import kotlin.jvm.JvmMultifileClass
import kotlin.jvm.JvmName

/** The first bit of the padding alone. NIST added the bits before it when it turned Keccak into SHA-3. */
private const val KECCAK_PADDING = 0x01

/**
 * The Keccak-256 digest of [data], which has 32 bytes: the hash function of Ethereum.
 *
 * It differs from [sha3_256] in the padding of the message, so the two give different digests.
 */
public fun keccak256(data: ByteArray): ByteArray = Keccak256().update(data).digest()

/** Computes the Keccak-256 digest of a message that arrives in parts. [KeccakHash] has its functions. */
public class Keccak256 private constructor(sponge: Sponge) : KeccakHash<Keccak256>(sponge, OUTPUT_SIZE, ::Keccak256) {
    public constructor() : this(Sponge(BLOCK_SIZE, KECCAK_PADDING))

    public companion object {
        /** The number of bytes in a digest. */
        public const val OUTPUT_SIZE: Int = 32

        private const val BLOCK_SIZE = 136
    }
}
