package dev.eukleis.ciphers.chacha

import dev.eukleis.ciphers.AeadAlgorithm

internal actual fun vectorChaChaPoly1305(
    nonceSize: Int,
    key: ByteArray,
    streamOf: (key: ByteArray, nonce: ByteArray) -> ChaCha20,
): AeadAlgorithm? = null
