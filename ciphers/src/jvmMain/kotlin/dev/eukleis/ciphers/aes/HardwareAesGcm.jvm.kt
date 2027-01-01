package dev.eukleis.ciphers.aes

import dev.eukleis.ciphers.AeadAlgorithm
import java.security.Provider
import java.security.Security

// Asked once. The answer cannot change while the program runs.
private val version = androidVersion()
private val provider = providerForAndroid(version)
private val sizes = sizesForAndroid(version)
private val isBuffered = isBufferedOnAndroid(version)

internal actual fun hardwareAesGcm(key: ByteArray): AeadAlgorithm? =
    provider?.let { AndroidAesGcm(key, it, sizes, isBuffered) }

/**
 * The part of Android that has the ciphers, when [AndroidAesGcm] can use it on this [version].
 *
 * It calls the C library BoringSSL. On a processor without AES instructions, the BoringSSL of
 * Android 9 reads tables, at places that depend on the key. The one of Android 10 can still do so on
 * 32-bit ARM. From Android 11 on, each ARM processor with NEON gets code without tables.
 *
 * The name matters. Without it, Android can choose the provider of an app or the slower Bouncy Castle.
 */
internal fun providerForAndroid(version: Int?): Provider? =
    if (version != null && version >= ANDROID_11) Security.getProvider("AndroidOpenSSL") else null

/**
 * The sizes of a text for which the cipher of Android is a gain on this [version].
 *
 * A cipher with a buffer needs memory for up to three times the text, and for the copy that
 * [AndroidAesGcm] makes in `decrypt`. The next cipher of the app, for any message, then starts with a
 * buffer as long as this text. So a long text stays with the Kotlin code there.
 */
internal fun sizesForAndroid(version: Int?): IntRange =
    SHORTEST..(if (isBufferedOnAndroid(version)) LONGEST_UP_TO_ANDROID_15 else Int.MAX_VALUE)

/** Whether the cipher of Android first copies each message to a buffer, as it does up to Android 15. */
internal fun isBufferedOnAndroid(version: Int?): Boolean = version != null && version < ANDROID_16

/** The API level of Android, or null on another JVM. Both use the same class files. */
internal fun androidVersion(): Int? = try {
    Class.forName("android.os.Build\$VERSION").getField("SDK_INT").getInt(null)
} catch (_: ReflectiveOperationException) {
    null
}

private const val ANDROID_11 = 30
private const val ANDROID_16 = 36

/**
 * The cipher of Android takes 2 to 7 µs to start. On Android 11, the Kotlin code encrypts a shorter
 * text in that time. Android 17 would already gain about 2 µs for 256 bytes.
 */
private const val SHORTEST = 512

/** 4 MiB */
private const val LONGEST_UP_TO_ANDROID_15 = 4 shl 20
