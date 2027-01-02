package dev.eukleis.pq.mlkem

/**
 * One of the three parameter sets of section 8 of FIPS 203.
 *
 * @property k the number of polynomials in a vector. The matrix has k · k of them.
 * @property eta1 the largest size of the secret numbers. The noise that [EncapsulationKey] adds has a
 * size of at most [ETA2] in all three sets.
 * @property du the number of bits for each number of the first part of a ciphertext, a vector
 * @property dv the number of bits for each number of the second part, a polynomial
 */
internal class ParameterSet private constructor(val name: String, val k: Int, val eta1: Int, val du: Int, val dv: Int) {
    /** k polynomials in 12 bits for each number, and the seed of the matrix. */
    val encapsulationKeySize: Int = 384 * k + SEED_SIZE

    val ciphertextSize: Int = 32 * (du * k + dv)

    companion object {
        val ML_KEM_512 = ParameterSet("ML-KEM-512", k = 2, eta1 = 3, du = 10, dv = 4)
        val ML_KEM_768 = ParameterSet("ML-KEM-768", k = 3, eta1 = 2, du = 10, dv = 4)
        val ML_KEM_1024 = ParameterSet("ML-KEM-1024", k = 4, eta1 = 2, du = 11, dv = 5)
    }
}

internal const val ETA2 = 2

/** The number of bytes in each seed, in the message that a ciphertext carries, and in a shared secret. */
internal const val SEED_SIZE = 32
