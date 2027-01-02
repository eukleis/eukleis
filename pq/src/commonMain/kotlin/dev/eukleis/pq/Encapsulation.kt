package dev.eukleis.pq

/**
 * What the `encapsulate` of a public key gives: a new secret, and the bytes that carry it to the
 * owner of the private key.
 */
public class Encapsulation internal constructor(
    /**
     * 32 bytes that only the caller and the owner of the private key know. Do not send them.
     *
     * Every use of this property returns the same array, which the caller can overwrite after use.
     */
    public val sharedSecret: ByteArray,
    /** The bytes to send to the owner of the private key, whose `decapsulate` gets [sharedSecret] from them. */
    public val ciphertext: ByteArray,
)
