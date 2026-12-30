package dev.eukleis.ciphers.aes

import dev.eukleis.ciphers.AeadAlgorithm

internal actual fun hardwareAesGcm(nonceSize: Int, key: ByteArray): AeadAlgorithm? = null
