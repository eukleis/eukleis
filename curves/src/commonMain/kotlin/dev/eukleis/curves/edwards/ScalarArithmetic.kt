package dev.eukleis.curves.edwards

/**
 * What signing and verifying do with scalars, the numbers mod the order n of the base point of a
 * curve. A number is an array of bytes with the highest first, and a scalar has 32 of them.
 *
 * The functions read no array twice, and those for secrets overwrite the copies that they make. The
 * same instructions run and the same array indices are read for every number.
 */
internal interface ScalarArithmetic {
    /** The remainder mod n of the number in the 64 bytes of [number]. */
    fun remainder(number: ByteArray): ByteArray

    /** a·b + c mod n, for numbers of 32 bytes. [c] has to be below n, and [a] and [b] do not. */
    fun multiplyAndAdd(a: ByteArray, b: ByteArray, c: ByteArray): ByteArray

    /**
     * Whether the number in the 32 bytes of [number] is below n. This is for numbers that are no
     * secret, such as the one in a signature: the function does not overwrite its copy.
     */
    fun isBelowOrder(number: ByteArray): Boolean
}
