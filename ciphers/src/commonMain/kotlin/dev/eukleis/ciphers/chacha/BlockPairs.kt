package dev.eukleis.ciphers.chacha

/**
 * Whether [ChaCha20] and [Poly1305] process two blocks at a time from 128 bytes on. The result is
 * the same either way.
 *
 * Pairs are faster on the JVM and on JS. On Wasm, pairs in [Poly1305] added about 13 % to the time of
 * long messages, and pairs in [ChaCha20] doubled it. The reason in [ChaCha20]: Kotlin/Wasm checks
 * the index of each array access in a function, and V8 13.6 stops inlining after about 60 calls in
 * one function. The code for two blocks has more.
 *
 * On native, the ciphers encrypt and authenticate with C code ([vectorChaChaPoly1305]). There, only
 * tests and the constant-time check process long messages with these two classes.
 */
internal expect val processesBlockPairs: Boolean
