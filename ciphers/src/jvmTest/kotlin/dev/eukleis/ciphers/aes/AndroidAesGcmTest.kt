@file:OptIn(InternalEukleisApi::class)

package dev.eukleis.ciphers.aes

import dev.eukleis.ciphers.Aead
import dev.eukleis.ciphers.Aes256Gcm
import dev.eukleis.ciphers.Aes256GcmVectorsTest
import dev.eukleis.ciphers.TAG_SIZE
import dev.eukleis.ciphers.aesGcm
import dev.eukleis.ciphers.decrypted
import dev.eukleis.ciphers.encrypted
import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.core.androidVersion
import dev.eukleis.testkit.HeapDump
import java.security.AlgorithmParameters
import java.security.Key
import java.security.NoSuchAlgorithmException
import java.security.Provider
import java.security.SecureRandom
import java.security.Security
import java.security.spec.AlgorithmParameterSpec
import javax.crypto.CipherSpi
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import org.conscrypt.Conscrypt
import org.junit.Assume.assumeTrue

// On Android, the cipher of the system. On another JVM, the same cipher from the library Conscrypt,
// which Google publishes with classes of other names.
private val conscrypt: Provider =
    providerForAndroid(androidVersion()) ?: Conscrypt.newProviderBuilder().setName("AndroidOpenSSL").build()

private val allSizes = 0..Int.MAX_VALUE

// For texts of every size, because most of the tests have short ones.
private fun androidAesGcm(key: ByteArray) = AndroidAesGcm(key, conscrypt, allSizes, isBuffered = false)

/** [Aes256Gcm] with the cipher of Android. */
internal class AndroidAes256Gcm(key: ByteArray) : Aead(Aes256Gcm.NONCE_SIZE..Int.MAX_VALUE, androidAesGcm(key))

class AndroidAes256GcmTest : Aes256GcmVectorsTest(::AndroidAes256Gcm)

/** As up to Android 15 */
class BufferedAndroidAesGcmTest : FastAesGcmTest({ AndroidAesGcm(it, conscrypt, allSizes, isBuffered = true) })

class AndroidAesGcmTest : FastAesGcmTest(::androidAesGcm) {
    private val key = ByteArray(32) { (it + 1).toByte() }
    private val nonce = ByteArray(12)
    private val plaintext = ByteArray(100) { (it + 1).toByte() }

    // With this one, each call of the cipher of Android fails.
    private val withoutCipher = Security.getProviders().first { provider -> provider.services.none { it.type == "Cipher" } }

    // The cipher of older versions can read tables, at places that depend on the key.
    @Test
    fun onlyAndroid11AndLaterUseTheCipherOfTheSystem() {
        Security.addProvider(conscrypt)
        try {
            assertSame(conscrypt, providerForAndroid(version = 30))
            assertSame(conscrypt, providerForAndroid(version = 37))
            assertNull(providerForAndroid(version = 29))
        } finally {
            Security.removeProvider(conscrypt.name)
        }
        assertNull(providerForAndroid(version = 30), "without the provider")
    }

    // Shorter messages take longer with the cipher of the system. Up to Android 15, longer ones need
    // much more memory.
    @Test
    fun onlyMessagesFrom512BytesOnUseTheCipherOfTheSystem() {
        assertEquals(512..(4 shl 20), sizesForAndroid(version = 30))
        assertEquals(512..(4 shl 20), sizesForAndroid(version = 35))
        assertEquals(512..Int.MAX_VALUE, sizesForAndroid(version = 36))
    }

    @Test
    fun onlyUpToAndroid15TheCipherOfTheSystemHasABuffer() {
        assertTrue(isBufferedOnAndroid(version = 30))
        assertTrue(isBufferedOnAndroid(version = 35))
        assertFalse(isBufferedOnAndroid(version = 36))
    }

    @Test
    fun onlyMessagesOfTheGivenSizesUseTheCipherOfTheSystem() {
        for (size in listOf(0, 9, 21)) {
            val cipher = AndroidAesGcm(key, withoutCipher, sizes = 10..20, isBuffered = false)
            val ciphertext = cipher.encrypted(ByteArray(size), nonce, ByteArray(0))
            assertContentEquals(ByteArray(size), cipher.decrypted(ciphertext, nonce, ByteArray(0)), "$size bytes")
        }
        for (size in listOf(10, 20)) {
            val cipher = AndroidAesGcm(key, withoutCipher, sizes = 10..20, isBuffered = false)
            assertFailsWith<NoSuchAlgorithmException>("encrypt $size bytes") { cipher.encrypted(ByteArray(size), nonce, ByteArray(0)) }
            assertFailsWith<NoSuchAlgorithmException>("decrypt $size bytes") { cipher.decrypted(ByteArray(size + TAG_SIZE), nonce, ByteArray(0)) }
        }
    }

    @Test
    fun aes256GcmUsesTheCipherOfTheSystemOnAndroid() {
        val version = androidVersion()
        val cipher = aesGcm(key)
        if (version == null) {
            assertIs<AesGcm>(cipher)
        } else {
            assertIs<AndroidAesGcm>(cipher)
            assertEquals(sizesForAndroid(version), cipher.sizes)
            assertEquals(isBufferedOnAndroid(version), cipher.isBuffered)
        }
    }

    @Test
    fun aMessageWithoutMemoryForItsCopyUsesTheKotlinCode() {
        val quarter = Runtime.getRuntime().maxMemory() / 4
        assumeTrue("no array can have a quarter of this memory", quarter < Int.MAX_VALUE - 100)
        val cipher = AndroidAesGcm(key, WithoutMemory(isForAssociatedData = false), allSizes, isBuffered = false)
        val start = AesGcm(key).encrypted(ByteArray(1000), nonce, ByteArray(0)).copyOf(1000)
        // Three arrays of that size. So there is no room for a fourth one.
        val arrays = List(3) { ByteArray(quarter.toInt()) }

        val message = arrays[0]
        cipher.encrypt(message, nonce, ByteArray(0))
        val isRight = cipher.decrypt(message, tag = ByteArray(TAG_SIZE), nonce, ByteArray(0))

        assertContentEquals(start, message.copyOf(1000))
        assertFalse(isRight)
        assertEquals(0, arrays[1][0] + arrays[2][0], "the other arrays, which have to be there until now")
    }

    // The cipher of Android makes the copy.
    @Test
    fun associatedDataWithoutMemoryForItsCopyUsesTheKotlinCode() {
        val expected = AesGcm(key).encrypted(plaintext, nonce, plaintext)
        for (isBuffered in listOf(false, true)) {
            val cipher = AndroidAesGcm(key, WithoutMemory(isForAssociatedData = true), allSizes, isBuffered)
            assertContentEquals(expected, cipher.encrypted(plaintext, nonce, plaintext))
            assertContentEquals(plaintext, cipher.decrypted(expected, nonce, plaintext))
        }
    }

    // The Kotlin code would encrypt it a second time, which gives the plaintext.
    @Test
    fun aMessageThatTheCipherHasEncryptedIsNotEncryptedAgain() {
        for (isBuffered in listOf(false, true)) {
            val cipher = AndroidAesGcm(key, WithoutMemory(isForAssociatedData = false), allSizes, isBuffered)
            val result = plaintext.copyOf(plaintext.size + TAG_SIZE)

            assertFailsWith<OutOfMemoryError> { cipher.encrypt(result, nonce, ByteArray(0)) }

            assertContentEquals(ByteArray(result.size) { ENCRYPTED }, result)
            if (!isBuffered) assertContentEquals(ByteArray(plaintext.size), lastMessage, "the copy of the message")
        }
    }

    @Test
    fun aMessageMakesNoCopyOfTheKey() {
        assumeThatHeapDumpsWork()
        val cipher = androidAesGcm(key)

        val heap = HeapDump.after { cipher.encrypted(ByteArray(100), nonce, ByteArray(0)) }

        // The one of this test and the one of the object
        assertEquals(2, heap.byteArrays(key.size).count { it == key.toList() })
    }

    @Test
    fun encryptLeavesNoCopyOfTheMessage() {
        assumeThatHeapDumpsWork()
        val cipher = androidAesGcm(key)

        val heap = HeapDump.after { cipher.encrypted(plaintext, nonce, ByteArray(0)) }

        assertEquals(1, copiesOfThePlaintext(heap), "arrays with the message, one of them the one of this test")
    }

    @Test
    fun decryptLeavesNoCopyOfTheMessage() {
        assumeThatHeapDumpsWork()
        val cipher = androidAesGcm(key)
        val ciphertext = cipher.encrypted(plaintext, nonce, ByteArray(0))

        val heap = HeapDump.after { cipher.decrypted(ciphertext, nonce, ByteArray(0)) }

        assertEquals(2, copiesOfThePlaintext(heap), "arrays with the message: the one of this test, and the result")
    }

    private fun copiesOfThePlaintext(heap: HeapDump): Int =
        listOf(plaintext.size, plaintext.size + TAG_SIZE).sumOf { size ->
            heap.byteArrays(size).count { it.take(plaintext.size) == plaintext.toList() }
        }

    // They come from a class of HotSpot, which Android does not have.
    private fun assumeThatHeapDumpsWork() = assumeTrue(androidVersion() == null)
}

/**
 * A provider whose cipher finds no memory: for the associated data, or in `doFinal` after it has
 * written the result.
 */
// Android has only this constructor, which Java deprecates.
@Suppress("DEPRECATION")
private class WithoutMemory(isForAssociatedData: Boolean) : Provider("WithoutMemory", 1.0, "for tests") {
    init {
        val cipher = if (isForAssociatedData) WithoutMemoryForAssociatedData::class else WithoutMemoryAfterTheMessage::class
        put("Cipher.AES/GCM/NoPadding", cipher.java.name)
    }
}

private const val ENCRYPTED: Byte = 77

/** The array with the message that [WithoutMemoryAfterTheMessage] got last. */
private var lastMessage: ByteArray? = null

internal class WithoutMemoryForAssociatedData : FakeCipher() {
    override fun engineUpdateAAD(src: ByteArray, offset: Int, len: Int) = throw OutOfMemoryError("for tests")
}

internal class WithoutMemoryAfterTheMessage : FakeCipher() {
    override fun engineDoFinal(input: ByteArray, inputOffset: Int, inputLen: Int, output: ByteArray, outputOffset: Int): Int {
        lastMessage = input
        output.fill(ENCRYPTED)
        throw OutOfMemoryError("for tests")
    }
}

/** The functions that a cipher has to have. They do nothing. */
internal abstract class FakeCipher : CipherSpi() {
    override fun engineInit(opmode: Int, key: Key, random: SecureRandom) = Unit
    override fun engineInit(opmode: Int, key: Key, params: AlgorithmParameterSpec, random: SecureRandom) = Unit
    override fun engineInit(opmode: Int, key: Key, params: AlgorithmParameters, random: SecureRandom) = Unit
    override fun engineSetMode(mode: String) = Unit
    override fun engineSetPadding(padding: String) = Unit
    override fun engineGetBlockSize() = 16
    override fun engineGetOutputSize(inputLen: Int) = inputLen + TAG_SIZE
    override fun engineGetIV() = ByteArray(12)
    override fun engineGetParameters(): AlgorithmParameters? = null
    override fun engineUpdateAAD(src: ByteArray, offset: Int, len: Int) = Unit
    override fun engineUpdate(input: ByteArray, inputOffset: Int, inputLen: Int) = ByteArray(0)
    override fun engineUpdate(input: ByteArray, inputOffset: Int, inputLen: Int, output: ByteArray, outputOffset: Int) = 0
    override fun engineDoFinal(input: ByteArray, inputOffset: Int, inputLen: Int) = ByteArray(0)
    override fun engineDoFinal(input: ByteArray, inputOffset: Int, inputLen: Int, output: ByteArray, outputOffset: Int) = 0
}
