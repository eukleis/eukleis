package dev.eukleis.hashes.keccak

/**
 * The 200 bytes that Keccak-f[1600] mixes. They are 25 lanes of 64 bits, with the lowest byte of
 * each lane first. Section 3 of FIPS 202 defines the steps.
 *
 * A lane is a `Long`, and on JS two `Int`: JavaScript has no fast numbers of 64 bits.
 */
internal expect class KeccakState() {
    /** XORs [size] bytes into the state, a multiple of 8: those of [bytes] from [offset] on. */
    fun xor(bytes: ByteArray, offset: Int, size: Int)

    /** Keccak-f[1600]. */
    fun permute()

    /** Writes the first [size] bytes of the state, a multiple of 8, to [bytes] from [offset] on. */
    fun copyInto(bytes: ByteArray, offset: Int, size: Int)

    fun copy(): KeccakState

    fun clear()
}

/** The constant that each round adds to lane 0. Section 3.2.5 of FIPS 202 defines them. */
internal val ROUND_CONSTANTS = longArrayOf(
    0x0000000000000001, 0x0000000000008082, 0x800000000000808auL.toLong(), 0x8000000080008000uL.toLong(),
    0x000000000000808b, 0x0000000080000001, 0x8000000080008081uL.toLong(), 0x8000000000008009uL.toLong(),
    0x000000000000008a, 0x0000000000000088, 0x0000000080008009, 0x000000008000000a,
    0x000000008000808b, 0x800000000000008buL.toLong(), 0x8000000000008089uL.toLong(), 0x8000000000008003uL.toLong(),
    0x8000000000008002uL.toLong(), 0x8000000000000080uL.toLong(), 0x000000000000800a, 0x800000008000000auL.toLong(),
    0x8000000080008081uL.toLong(), 0x8000000000008080uL.toLong(), 0x0000000080000001, 0x8000000080008008uL.toLong(),
)
