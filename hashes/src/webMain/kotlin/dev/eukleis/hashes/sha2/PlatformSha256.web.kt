package dev.eukleis.hashes.sha2

internal actual fun platformSha256(firstBytes: Int): Sha256Algorithm? = null

internal actual val hardwareSha256: HardwareSha256? = null
