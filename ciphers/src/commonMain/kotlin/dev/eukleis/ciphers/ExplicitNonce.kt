package dev.eukleis.ciphers

/**
 * Marks the function that encrypts under a nonce the caller chooses, [Aead.encryptWithNonce].
 *
 * Two messages under one key and one nonce break the cipher. Opt in only where a protocol fixes
 * the nonce and makes sure that none repeats under one key.
 */
@RequiresOptIn(
    message = "A nonce that repeats under one key breaks the cipher. encrypt takes a new random nonce for each message.",
    level = RequiresOptIn.Level.ERROR,
)
@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.FUNCTION)
public annotation class ExplicitNonce
