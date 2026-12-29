package dev.eukleis.curves.weierstrass

import dev.eukleis.core.bytesToHex
import dev.eukleis.curves.p256Keys
import dev.eukleis.curves.secp256k1Keys
import dev.eukleis.testkit.hex
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

// Random bytes are almost never outside the range of a private key: about one time in 2^32 on
// P-256 and one time in 2^128 on secp256k1. So the random source of these tests is scripted.
// WeierstrassPrivateKeyTest has the tests of the other functions, through the public API.
class PrivateKeysTest {
    private val curves = listOf(
        dev.eukleis.curves.secp256k1.Curve to secp256k1Keys.aroundOrder,
        dev.eukleis.curves.p256.Curve to p256Keys.aroundOrder,
    )

    @Test
    fun theFirstNumberInTheRangeIsTheNewKey() {
        for ((curve, aroundOrder) in curves) {
            val (largestKey, order, aboveOrder) = aroundOrder
            val one = "1".padStart(64, '0')
            val outside = listOf("0".repeat(64), order, aboveOrder, "f".repeat(64))

            for (key in listOf(one, largestKey)) {
                val draws = ArrayDeque(outside + key + "2".repeat(64))
                assertEquals(key, bytesToHex(curve.newPrivateKey { hex(draws.removeFirst()) }))
                assertEquals(1, draws.size, "draws that are left")
            }
        }
    }

    // A test of an application can replace the random source of the platform with one that writes
    // only zeros. Without a limit, a new key would never come.
    @Test
    fun aSourceWithoutANumberInTheRangeIsAnError() {
        for ((curve, _) in curves) {
            var draws = 0
            val failure = assertFailsWith<IllegalStateException> {
                curve.newPrivateKey {
                    draws++
                    ByteArray(32)
                }
            }
            assertEquals("the random source gave no number from 1 to n-1 in 8 draws", failure.message)
            assertEquals(8, draws)
        }
    }

    @Test
    fun theLastDrawCanBeTheKey() {
        for ((curve, _) in curves) {
            val draws = ArrayDeque(List(7) { ByteArray(32) } + ByteArray(32) { 1 })
            assertEquals("01".repeat(32), bytesToHex(curve.newPrivateKey { draws.removeFirst() }))
        }
    }
}
