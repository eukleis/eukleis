package dev.eukleis.ciphers.chacha

import dev.eukleis.ciphers.rfc8439Poly1305
import dev.eukleis.core.bytesToHex
import dev.eukleis.testkit.hex
import kotlin.test.Test
import kotlin.test.assertEquals

class Poly1305Test {
    // The other four texts of the RFC end in a part of a block. The ciphers have no such text,
    // because they add zeros up to the end of a block, and Poly1305 of this module does that too.
    @Test
    fun theTagsOfTextsOfWholeBlocksMatch() {
        var count = 0
        rfc8439Poly1305.forEachCase({ it.bytes("Text").size % 16 == 0 }) { case ->
            assertEquals(case["Tag"], tag(case.bytes("Key"), case.bytes("Text")))
            count++
        }
        assertEquals(8, count)
    }

    // A key and a text of ones only, as one part and as parts of one block, and then a text without
    // a pattern. Python's integers gave the tags.
    @Test
    fun theTagsOfLongTextsMatch() {
        val ones = ByteArray(32) { -1 }
        assertEquals("2827279b4c1d3e6b93286238199e131a", tag(ones, ByteArray(4096) { -1 }))
        assertEquals("2827279b4c1d3e6b93286238199e131a", tag(ones, *Array(256) { ByteArray(16) { -1 } }))

        val key = ByteArray(32) { it.toByte() }
        assertEquals("a7c9892ffafc3b9e8082cb9f917e5bc5", tag(key, ByteArray(4096) { (it * it + 3 * it).toByte() }))
    }

    // From 128 bytes on, the code takes two blocks at a time. Python's integers gave the tags.
    @Test
    fun theTagsOfTextsWithAbout128BytesMatch() {
        val tags = mapOf(
            127 to "763371e10eda4d93a9660bcd096654ac",
            128 to "16ef4ad9240ea0033813d6b5108b97b5",
            144 to "05ea61fda6ce623268428461026ca6df",
            160 to "13b76a979db3e2ad3065333169cd50b1",
            175 to "c5791cff1ec309e6d01eb05b6c4d372f",
        )
        val key = ByteArray(32) { it.toByte() }
        for ((size, tag) in tags) {
            assertEquals(tag, tag(key, ByteArray(size) { (it * it + 3 * it).toByte() }), "$size bytes")
        }
    }

    // Parts of one block take the code for single blocks. The first part stands for associated data.
    @Test
    fun aLongPartGivesTheTagOfItsBlocks() {
        val key = ByteArray(32) { (it * it + 100).toByte() }
        val first = ByteArray(16) { (it + 1).toByte() }
        for (count in 1..20) {
            val part = ByteArray(16 * count) { (it * it + 7 * it).toByte() }
            val blocks = Array(count) { part.copyOfRange(16 * it, 16 * it + 16) }
            assertEquals(tag(key, first, *blocks), tag(key, first, part), "$count blocks")
        }
    }

    // At the end, the limbs can hold a number below 0 or above p, and the code takes the multiple of
    // p out of it. A random text comes near a multiple of p about once in 2^128 times. A search
    // with Python found these keys and texts, and Python's integers gave the tags.
    @Test
    fun theTagsNextToAMultipleOfPMatch() {
        val s = "0102030405060708090a0b0c0d0e0f10"
        val cases = listOf(
            Case("-2p", "4272300ac4c0cb0a405e6701b0bd0b00", "bf0a0c15ab05d8a0f929990e9117e525777250de2c8473731caede0e824435bd", s),
            Case("-p - 5", "3eb36704f43f6108e036ce0580690304", "a2855982ebe27f70a146833b7f4e38b07a7a6ca5d16e352140fb94fd920f9ef4", "f701030405060708090a0b0c0d0e0f10"),
            Case("-p - 1", "148e730cf052710850e9b10b4c6e430b", "53fe9bea694f1c5bf0c62efddf15974dab6a8b7e0c8905f3415dc03d18dbf843", "fb01030405060708090a0b0c0d0e0f10"),
            Case("p - 1", "36a0ac03e448a604acbcd30a58028608", "b352f02ea7e5aa5b5c9246dfbf110cad7389fe70a09f67008d5f329004dfd8d9", "fb01030405060708090a0b0c0d0e0f10"),
            Case("p", "c96c6d0408fb990cb02cf6059440c70d", "10d8d8bf875ed62a07f58eb06bb3be0d83c65d28de53d2c5377efc2859562e79", s),
            Case("p + 4", "6f57200d209de80360e56200942e7b01", "6a7831ec2bd9ada56dd4f4df4be7fba663af8e48367e614dcad2929c55c5feab", "0502030405060708090a0b0c0d0e0f10"),
        )
        for (case in cases) assertEquals(case.tag, tag(hex(case.r + s), hex(case.text)), "the limbs hold ${case.number}")
    }

    private class Case(val number: String, val r: String, val text: String, val tag: String)

    @Test
    fun eachPartGetsZerosUpToTheEndOfABlock() {
        val key = ByteArray(32) { (it + 1).toByte() }
        for (size in listOf(0, 1, 15, 16, 17, 31, 33)) {
            val part = ByteArray(size) { (it + 100).toByte() }
            val padded = part.copyOf((size + 15) / 16 * 16)
            assertEquals(tag(key, padded, padded), tag(key, part, part), "$size bytes")
        }
    }

    @Test
    fun bytesFromTheEndIndexOnDoNotCount() {
        val key = ByteArray(32) { (it + 1).toByte() }
        for (end in listOf(0, 5, 16, 20, 32)) {
            val data = ByteArray(40) { (it + 100).toByte() }
            val poly1305 = Poly1305(key)
            poly1305.update(data, end)
            assertEquals(tag(key, data.copyOf(end)), bytesToHex(poly1305.digest()), "$end bytes")
        }
    }

    private fun tag(key: ByteArray, vararg parts: ByteArray): String {
        val poly1305 = Poly1305(key)
        for (part in parts) poly1305.update(part)
        return bytesToHex(poly1305.digest())
    }
}
