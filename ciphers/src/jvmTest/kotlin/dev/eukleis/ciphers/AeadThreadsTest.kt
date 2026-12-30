package dev.eukleis.ciphers

import dev.eukleis.ciphers.aes.Aes256
import dev.eukleis.ciphers.aes.AesGcm
import dev.eukleis.ciphers.aes.GhashKey
import dev.eukleis.core.bytesToHex
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

// Several threads can use one cipher object, and another thread can write to an array during a
// call. The tests run on the JVM, where they can start threads that share an object or an array.
class AeadThreadsTest {
    private val key = ByteArray(32) { it.toByte() }

    @Test
    fun exactlyOneOfTheCallsWithOneNonceEncrypts() {
        val cipher = ChaCha20Poly1305(key)
        val rounds = 5000
        // For each thread, the rounds in which it was the one that encrypted
        val encrypted = inThreads { _, wait ->
            (0 until rounds).filter { round ->
                val nonce = nonce(round)
                wait()
                try {
                    cipher.encrypt(ByteArray(0), nonce)
                    true
                } catch (failure: IllegalStateException) {
                    assertEquals("this object has encrypted a message under this nonce before", failure.message)
                    false
                }
            }
        }
        assertEquals((0 until rounds).toList(), encrypted.flatten().sorted())
    }

    // In each round, the nonces of the threads differ in the first byte only. The set looks at that
    // byte last, so all threads want the same empty place at the same time.
    @Test
    fun theCipherAcceptsAndRemembersTheNoncesOfAllThreads() {
        val rounds = 5000
        val cipher = ChaCha20Poly1305(key)
        val nonces = inThreads { number, wait ->
            List(rounds) { round ->
                nonce(round).also { it[0] = number.toByte() }.also {
                    wait()
                    cipher.encrypt(ByteArray(0), it)
                }
            }
        }.flatten()
        assertEquals(THREADS * rounds, nonces.map { bytesToHex(it) }.toSet().size)
        for (nonce in nonces) {
            assertFailsWith<IllegalStateException>(bytesToHex(nonce)) { cipher.encrypt(ByteArray(0), nonce) }
        }
    }

    // An array that an object used for each message would mix the messages of the threads.
    @Test
    fun threadsThatShareACipherGetTheirOwnCiphertexts() {
        for (cipherOf in listOf(::ChaCha20Poly1305, ::Aes256Gcm)) {
            val messages = 2000
            val shared = cipherOf(key)
            val ciphertexts = inThreads { number, wait ->
                wait()
                List(messages) { shared.encrypt(plaintext(number, it), nonce(messages * number + it)) }
            }
            for (number in 0 until THREADS) for (message in 0 until messages) {
                val nonce = nonce(messages * number + message)
                val expected = cipherOf(key).encrypt(plaintext(number, message), nonce)
                assertEquals(bytesToHex(expected), bytesToHex(ciphertexts[number][message]), "${shared::class.simpleName}, $number, $message")
            }
        }
    }

    // The test above needs two threads that use such an array at the same time, and that takes luck.
    // This one finds the array itself.
    @Test
    fun theObjectsOfAesThatThreadsShareHoldNoArrayButTheKeys() {
        assertEquals(emptySet(), nonZeroElements(AesGcm(nonceSize = 12, key)).keys)
        assertEquals(setOf("roundKeys"), nonZeroElements(Aes256(key)).keys)
        assertEquals(setOf("words"), nonZeroElements(GhashKey(ByteArray(16))).keys)
    }

    private fun plaintext(number: Int, message: Int): ByteArray = ByteArray(100) { (number + message * it).toByte() }

    // If the object remembered one nonce and encrypted under another one, it would later encrypt
    // a second message under the other one.
    @Test
    fun aNonceThatChangesDuringTheCallIsRememberedAsItWasUsed() {
        val nonces = listOf(ByteArray(12) { 1 }, ByteArray(12) { 2 })
        val nonceOf = nonces.associateBy { bytesToHex(ChaCha20Poly1305(key).encrypt(ByteArray(0), it)) }

        val seen = HashSet<String>()
        whileAnotherThreadWrites(nonces) { shared ->
            var calls = 0
            while (calls < 20_000 || seen.size < 2 && calls < 200_000) {
                val cipher = ChaCha20Poly1305(key)
                val ciphertext = bytesToHex(cipher.encrypt(ByteArray(0), shared))
                // A half-written nonce is neither of the two.
                val nonce = nonceOf[ciphertext]
                if (nonce != null) {
                    assertFailsWith<IllegalStateException>("after $calls calls") { cipher.encrypt(ByteArray(0), nonce) }
                    seen += ciphertext
                }
                calls++
            }
        }
        assertEquals(nonceOf.keys, seen, "the ciphertexts that came up")
    }

    // The tag must cover the same bytes that the function decrypts.
    @Test
    fun aCiphertextThatChangesDuringTheCallGivesThePlaintextOrNothing() {
        for (cipher in listOf(ChaCha20Poly1305(key), Aes256Gcm(key))) assertDecryptsWhatTheTagCovers(cipher)
    }

    private fun assertDecryptsWhatTheTagCovers(cipher: Aead) {
        val nonce = ByteArray(12)
        val plaintext = ByteArray(256) { it.toByte() }
        val ciphertext = cipher.encrypt(plaintext, nonce)
        val changed = ciphertext.copyOf().also { for (index in plaintext.indices) it[index] = (it[index] + 1).toByte() }

        val seen = HashSet<Boolean>()
        whileAnotherThreadWrites(listOf(ciphertext, changed)) { shared ->
            var calls = 0
            while (calls < 20_000 || seen.size < 2 && calls < 200_000) {
                val decrypted = try {
                    cipher.decrypt(shared, nonce)
                } catch (_: InvalidCiphertextException) {
                    null
                }
                if (decrypted != null) assertEquals(bytesToHex(plaintext), bytesToHex(decrypted), "after $calls calls")
                seen += decrypted != null
                calls++
            }
        }
        assertEquals(setOf(true, false), seen, "whether the ciphertext was valid")
    }

    private fun nonce(number: Int): ByteArray =
        ByteArray(12).also { for (index in 0 until 4) it[11 - index] = (number shr (8 * index)).toByte() }

    /**
     * The results of [work], which runs in [THREADS] threads with the numbers from 0 on. Its second
     * argument waits until all threads call it, so that they go on at the same time.
     */
    private fun <T> inThreads(work: (number: Int, wait: () -> Unit) -> T): List<T> {
        val barrier = CyclicBarrier(THREADS)
        val results = ConcurrentHashMap<Int, T>()
        // When one thread fails, the others wait for it in vain, so they fail 10 seconds later.
        val firstFailure = AtomicReference<Throwable>()
        val threads = List(THREADS) { number ->
            thread(isDaemon = true) {
                runCatching { work(number) { barrier.await(10, TimeUnit.SECONDS) } }
                    .onSuccess { results[number] = it }
                    .onFailure { firstFailure.compareAndSet(null, it) }
            }
        }
        for (thread in threads) thread.join()
        firstFailure.get()?.let { throw it }
        return List(THREADS) { results.getValue(it) }
    }

    /** Calls [test] with an array to which another thread writes the [values] again and again. */
    private fun whileAnotherThreadWrites(values: List<ByteArray>, test: (shared: ByteArray) -> Unit) {
        val shared = values[0].copyOf()
        val isDone = AtomicBoolean(false)
        val writer = thread(isDaemon = true) {
            while (!isDone.get()) for (value in values) value.copyInto(shared)
        }
        try {
            test(shared)
        } finally {
            isDone.set(true)
            writer.join()
        }
    }

    private companion object {
        const val THREADS = 4
    }
}
