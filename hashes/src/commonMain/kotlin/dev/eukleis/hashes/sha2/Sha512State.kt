package dev.eukleis.hashes.sha2

/** The number of bytes that [Sha512State] adds in one step. */
internal const val SHA512_BLOCK_SIZE = 128

/**
 * The eight words of 64 bits that SHA-512 computes from the blocks of a message. Section 6.4.2 of
 * FIPS 180-4 defines the steps.
 *
 * A word is a `Long`, and on JS two `Int`: JavaScript has no fast numbers of 64 bits.
 */
internal expect class Sha512State() {
    /** Adds [count] blocks: the bytes of [bytes] from [offset] on. Keeps nothing else of them. */
    fun addBlocks(bytes: ByteArray, offset: Int, count: Int)

    /** The 64 bytes of the state, with the highest byte of each word first. */
    fun toBytes(): ByteArray

    fun copy(): Sha512State

    fun clear()
}

/** H(0) of section 5.3.5 of FIPS 180-4. */
internal val INITIAL_STATE = longArrayOf(
    0x6a09e667f3bcc908, 0xbb67ae8584caa73buL.toLong(), 0x3c6ef372fe94f82b, 0xa54ff53a5f1d36f1uL.toLong(),
    0x510e527fade682d1, 0x9b05688c2b3e6c1fuL.toLong(), 0x1f83d9abfb41bd6b, 0x5be0cd19137e2179,
)

/** K of section 4.2.3 of FIPS 180-4. */
internal val ROUND_CONSTANTS = longArrayOf(
    0x428a2f98d728ae22, 0x7137449123ef65cd, 0xb5c0fbcfec4d3b2fuL.toLong(), 0xe9b5dba58189dbbcuL.toLong(),
    0x3956c25bf348b538, 0x59f111f1b605d019, 0x923f82a4af194f9buL.toLong(), 0xab1c5ed5da6d8118uL.toLong(),
    0xd807aa98a3030242uL.toLong(), 0x12835b0145706fbe, 0x243185be4ee4b28c, 0x550c7dc3d5ffb4e2,
    0x72be5d74f27b896f, 0x80deb1fe3b1696b1uL.toLong(), 0x9bdc06a725c71235uL.toLong(), 0xc19bf174cf692694uL.toLong(),
    0xe49b69c19ef14ad2uL.toLong(), 0xefbe4786384f25e3uL.toLong(), 0x0fc19dc68b8cd5b5, 0x240ca1cc77ac9c65,
    0x2de92c6f592b0275, 0x4a7484aa6ea6e483, 0x5cb0a9dcbd41fbd4, 0x76f988da831153b5,
    0x983e5152ee66dfabuL.toLong(), 0xa831c66d2db43210uL.toLong(), 0xb00327c898fb213fuL.toLong(), 0xbf597fc7beef0ee4uL.toLong(),
    0xc6e00bf33da88fc2uL.toLong(), 0xd5a79147930aa725uL.toLong(), 0x06ca6351e003826f, 0x142929670a0e6e70,
    0x27b70a8546d22ffc, 0x2e1b21385c26c926, 0x4d2c6dfc5ac42aed, 0x53380d139d95b3df,
    0x650a73548baf63de, 0x766a0abb3c77b2a8, 0x81c2c92e47edaee6uL.toLong(), 0x92722c851482353buL.toLong(),
    0xa2bfe8a14cf10364uL.toLong(), 0xa81a664bbc423001uL.toLong(), 0xc24b8b70d0f89791uL.toLong(), 0xc76c51a30654be30uL.toLong(),
    0xd192e819d6ef5218uL.toLong(), 0xd69906245565a910uL.toLong(), 0xf40e35855771202auL.toLong(), 0x106aa07032bbd1b8,
    0x19a4c116b8d2d0c8, 0x1e376c085141ab53, 0x2748774cdf8eeb99, 0x34b0bcb5e19b48a8,
    0x391c0cb3c5c95a63, 0x4ed8aa4ae3418acb, 0x5b9cca4f7763e373, 0x682e6ff3d6b2b8a3,
    0x748f82ee5defb2fc, 0x78a5636f43172f60, 0x84c87814a1f0ab72uL.toLong(), 0x8cc702081a6439ecuL.toLong(),
    0x90befffa23631e28uL.toLong(), 0xa4506cebde82bde9uL.toLong(), 0xbef9a3f7b2c67915uL.toLong(), 0xc67178f2e372532buL.toLong(),
    0xca273eceea26619cuL.toLong(), 0xd186b8c721c0c207uL.toLong(), 0xeada7dd6cde0eb1euL.toLong(), 0xf57d4f7fee6ed178uL.toLong(),
    0x06f067aa72176fba, 0x0a637dc5a2c898a6, 0x113f9804bef90dae, 0x1b710b35131c471b,
    0x28db77f523047d84, 0x32caab7b40c72493, 0x3c9ebe0a15c9bebc, 0x431d67c49c100d4c,
    0x4cc5d4becb3e42b6, 0x597f299cfc657e2a, 0x5fcb6fab3ad6faec, 0x6c44198c4a475817,
)
