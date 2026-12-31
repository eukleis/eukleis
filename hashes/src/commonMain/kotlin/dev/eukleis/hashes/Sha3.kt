// Java code finds the functions of hashes on one class, Hashes.
@file:JvmName("Hashes")
@file:JvmMultifileClass

package dev.eukleis.hashes

import dev.eukleis.hashes.keccak.Sponge
import kotlin.jvm.JvmMultifileClass
import kotlin.jvm.JvmName

// The names have an underscore because sha3256 and sha3224 would be easy to misread.

/** The bits 01 of section 6.1 of FIPS 202, which end the message, and the first bit of the padding. */
private const val SHA3_PADDING = 0x06

/** The SHA3-224 digest of [data], which has 28 bytes. */
public fun sha3_224(data: ByteArray): ByteArray = Sha3_224().update(data).digest()

/**
 * The SHA3-256 digest of [data], which has 32 bytes.
 *
 * Ethereum uses another function, [keccak256].
 */
public fun sha3_256(data: ByteArray): ByteArray = Sha3_256().update(data).digest()

/** The SHA3-384 digest of [data], which has 48 bytes. */
public fun sha3_384(data: ByteArray): ByteArray = Sha3_384().update(data).digest()

/** The SHA3-512 digest of [data], which has 64 bytes. */
public fun sha3_512(data: ByteArray): ByteArray = Sha3_512().update(data).digest()

/** Computes the SHA3-224 digest of a message that arrives in parts. [KeccakHash] has its functions. */
public class Sha3_224 private constructor(sponge: Sponge) : KeccakHash<Sha3_224>(sponge, OUTPUT_SIZE, ::Sha3_224) {
    public constructor() : this(Sponge(BLOCK_SIZE, SHA3_PADDING))

    public companion object {
        /** The number of bytes in a digest. */
        public const val OUTPUT_SIZE: Int = 28

        private const val BLOCK_SIZE = 144
    }
}

/** Computes the SHA3-256 digest of a message that arrives in parts. [KeccakHash] has its functions. */
public class Sha3_256 private constructor(sponge: Sponge) : KeccakHash<Sha3_256>(sponge, OUTPUT_SIZE, ::Sha3_256) {
    public constructor() : this(Sponge(BLOCK_SIZE, SHA3_PADDING))

    public companion object {
        /** The number of bytes in a digest. */
        public const val OUTPUT_SIZE: Int = 32

        private const val BLOCK_SIZE = 136
    }
}

/** Computes the SHA3-384 digest of a message that arrives in parts. [KeccakHash] has its functions. */
public class Sha3_384 private constructor(sponge: Sponge) : KeccakHash<Sha3_384>(sponge, OUTPUT_SIZE, ::Sha3_384) {
    public constructor() : this(Sponge(BLOCK_SIZE, SHA3_PADDING))

    public companion object {
        /** The number of bytes in a digest. */
        public const val OUTPUT_SIZE: Int = 48

        private const val BLOCK_SIZE = 104
    }
}

/** Computes the SHA3-512 digest of a message that arrives in parts. [KeccakHash] has its functions. */
public class Sha3_512 private constructor(sponge: Sponge) : KeccakHash<Sha3_512>(sponge, OUTPUT_SIZE, ::Sha3_512) {
    public constructor() : this(Sponge(BLOCK_SIZE, SHA3_PADDING))

    public companion object {
        /** The number of bytes in a digest. */
        public const val OUTPUT_SIZE: Int = 64

        private const val BLOCK_SIZE = 72
    }
}
