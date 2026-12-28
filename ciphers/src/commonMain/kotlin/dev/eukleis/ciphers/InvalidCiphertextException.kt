package dev.eukleis.ciphers

/**
 * Says that the bytes passed to a decryption are not what the key, the nonce and the associated
 * data produced.
 *
 * The ciphertext is too short to hold what its layout needs, its tag does not match, or the
 * nonce passed to [Aead.decryptWithNonce] has the wrong size. A wrong key, other associated data
 * and a changed byte all end here, and the exception does not say which of them it was.
 *
 * It is an [IllegalArgumentException]. A caller that decrypts bytes from another party catches
 * this class to tell a forged or damaged message from a mistake in its own code, such as a key
 * of the wrong size.
 */
public class InvalidCiphertextException(message: String) : IllegalArgumentException(message)
