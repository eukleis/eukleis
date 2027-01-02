package dev.eukleis.core

/** The API level of Android, or null on another JVM. Both use the same class files. */
@InternalEukleisApi
@JvmSynthetic
public fun androidVersion(): Int? = try {
    Class.forName("android.os.Build\$VERSION").getField("SDK_INT").getInt(null)
} catch (_: ReflectiveOperationException) {
    null
}
