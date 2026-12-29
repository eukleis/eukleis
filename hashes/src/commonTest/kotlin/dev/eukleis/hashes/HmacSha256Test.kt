package dev.eukleis.hashes

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class HmacSha256Test {
    // Test case 2 of RFC 4231.
    private val case = hmacSha256Rfc4231.cases[1]
    private val key = case.bytes("Key")
    private val message = case.bytes("Msg")
    private val tag = case.bytes("Mac")

    @Test
    fun tagsMatchRfc4231() {
        hmacSha256Rfc4231.forEachCase { case ->
            // Test case 5 states only the first 16 bytes of the tag.
            val tag = hmacSha256(case.bytes("Key"), case.bytes("Msg")).copyOf(case.int("Tlen"))

            assertContentEquals(case.bytes("Mac"), tag)
        }
    }

    @Test
    fun tagsMatchTheValidWycheproofTagsAndNoOthers() {
        hmacSha256Wycheproof.forEachCase { case ->
            val tag = hmacSha256(case.bytes("key"), case.bytes("msg")).copyOf(case.int("tagSize") / 8)

            assertEquals(case["result"] == "valid", tag.contentEquals(case.bytes("tag")), case["comment"])
        }
    }

    @Test
    fun aMessageInRandomPartsHasTheTagOfTheWholeMessage() {
        // A fixed seed, so that a failure comes back on the next run.
        val random = Random(6)

        hmacSha256Rfc4231.forEachCase { case ->
            val message = case.bytes("Msg")
            repeat(20) {
                val hmac = HmacSha256(case.bytes("Key"))
                var start = 0
                while (start < message.size) {
                    // A part can also be empty.
                    val end = minOf(message.size, start + random.nextInt(0, 100))
                    hmac.update(message, start, end)
                    start = end
                }
                assertContentEquals(case.bytes("Mac"), hmac.digest().copyOf(case.int("Tlen")))
            }
        }
    }

    @Test
    fun updateRefusesIndicesOutsideTheArrayAndKeepsTheMessage() {
        val hmac = HmacSha256(key).update(message)

        for ((start, end) in listOf(-1 to 3, 0 to 101, 3 to 2)) {
            assertFailsWith<IndexOutOfBoundsException>("from $start to $end") { hmac.update(ByteArray(100), start, end) }
        }

        assertContentEquals(tag, hmac.digest())
    }

    @Test
    fun theConstructorNeitherChangesNorKeepsTheKey() {
        val passed = key.copyOf()
        val hmac = HmacSha256(passed)
        assertContentEquals(key, passed)
        passed.fill(0)

        assertContentEquals(tag, hmac.update(message).digest())
    }

    @Test
    fun anObjectRefusesEveryCallAfterDigest() {
        val hmac = HmacSha256(key).update(message)
        assertContentEquals(tag, hmac.digest())

        assertFailsWith<IllegalStateException> { hmac.update(message) }
        assertFailsWith<IllegalStateException> { hmac.digest() }
        assertFailsWith<IllegalStateException> { hmac.copy() }
    }

    @Test
    fun aCopyAndItsOriginalAuthenticateDifferentMessages() {
        val otherEnd = ByteArray(70) { 0x5a }

        for (size in listOf(0, 1, message.size)) {
            val original = HmacSha256(key).update(message, 0, size)
            val copy = original.copy()
            original.update(message, size)
            copy.update(otherEnd)

            // The end of one message must not end or clear the other.
            assertContentEquals(hmacSha256(key, message.copyOf(size) + otherEnd), copy.digest(), "the copy after $size bytes")
            assertContentEquals(tag, original.digest(), "the original after $size bytes")
        }
    }
}
