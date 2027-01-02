@file:OptIn(InternalEukleisApi::class)

package dev.eukleis.hashes.sha2

import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.core.androidVersion
import java.security.GeneralSecurityException
import java.security.MessageDigest

// Asked once. The answer cannot change while the program runs.
private val version = androidVersion()
private val shortest = shortestForPlatform(version)

/**
 * Never gets a byte. A clone takes less time than another search for the provider.
 *
 * It is lazy because the first search takes some milliseconds, and HMAC does not need it.
 */
private val unusedDigest by lazy { digestOfPlatform(version) }

internal actual fun platformSha256(firstBytes: Int): Sha256Algorithm? =
    if (firstBytes < shortest) null else unusedDigest?.let { MessageDigestSha256(it.clone() as MessageDigest) }

internal actual val hardwareSha256: HardwareSha256? = null

/**
 * The SHA-256 of Android when its [version] is not null, and else the one of the JDK. Null when there is none.
 *
 * The name of the provider matters. Without it, an application can put another one in its place,
 * which can be slower, keep the message, or refuse to be cloned.
 */
internal fun digestOfPlatform(version: Int?): MessageDigest? {
    if (version != null && version < ANDROID_11) return null
    return try {
        MessageDigest.getInstance("SHA-256", if (version == null) "SUN" else "AndroidOpenSSL")
    } catch (_: GeneralSecurityException) {
        null
    }
}

/**
 * The size of the first part of a message from which on the digest of the platform is a gain.
 *
 * The JDK is faster for every size. On Android, each call goes from Java to C, and the Kotlin code
 * hashes a few hundred bytes in that time.
 */
internal fun shortestForPlatform(version: Int?): Int = if (version == null) 1 else 1024

/** Earlier versions were not measured. */
private const val ANDROID_11 = 30
