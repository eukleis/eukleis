@file:OptIn(ExperimentalWasmJsInterop::class)

package dev.eukleis.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * `randomBytes` in a JavaScript runtime whose `crypto` the test replaces: with nothing, with an
 * object that lacks `getRandomValues`, and with a `getRandomValues` that the test scripts.
 */
class WebRandomSourceTest {
    private fun <T> withCrypto(kind: String, block: () -> T): T {
        replaceCrypto(kind)
        val result = try {
            block()
        } finally {
            restoreCrypto()
        }
        // The runtime has its source back, so the tests that run after this one have it too.
        assertEquals(256, randomBytes(65_536).toSet().size)
        return result
    }

    private fun assertFailsWithoutSource(crypto: String) {
        val error = withCrypto(crypto) {
            assertFailsWith<IllegalStateException>("crypto is $crypto") { randomBytes(16) }
        }

        assertEquals(
            "this JavaScript runtime has no crypto.getRandomValues, the only random source that randomBytes uses",
            error.message,
            "crypto is $crypto",
        )
    }

    @Test
    fun failsWhenTheRuntimeHasNoCrypto() {
        assertFailsWithoutSource(crypto = "undefined")
    }

    @Test
    fun failsWhenCryptoIsNull() {
        assertFailsWithoutSource(crypto = "null")
    }

    @Test
    fun failsWhenCryptoHasNoGetRandomValues() {
        assertFailsWithoutSource(crypto = "an empty object")
    }

    @Test
    fun failsWhenReadingCryptoThrows() {
        // Node.js built without OpenSSL defines crypto as a getter that throws.
        assertFailsWithoutSource(crypto = "a getter that throws")
    }

    @Test
    fun takesItsBytesFromGetRandomValuesAndWipesTheArraysItPassed() {
        // 65,540 bytes take a request for 65,536 and one for the last 4.
        val (bytes, requests) = withCrypto("a scripted source") { randomBytes(65_540) to scriptedRequests() }

        // The scripted source numbers its bytes across requests: byte n is n * 7 + 3.
        assertEquals(65_540, bytes.size)
        val firstWrong = bytes.indices.firstOrNull { bytes[it] != (it * 7 + 3).toByte() }
        assertEquals(null, firstWrong, "the first position with a byte that the source did not put there")
        assertEquals("65536 bytes, wiped; 4 bytes, wiped", requests)
    }

    @Test
    fun reportsAnErrorFromGetRandomValuesAsAnIllegalStateException() {
        val error = withCrypto("a source that throws an Error") {
            assertFailsWith<IllegalStateException> { randomBytes(16) }
        }

        assertEquals("crypto.getRandomValues failed: Error: no entropy", error.message)
    }

    @Test
    fun reportsAnyOtherValueFromGetRandomValuesAsAnIllegalStateException() {
        // JavaScript can throw a value of any type. Kotlin/JS catches only an Error as a Throwable.
        val error = withCrypto("a source that throws a string") {
            assertFailsWith<IllegalStateException> { randomBytes(16) }
        }

        assertEquals("crypto.getRandomValues failed: no entropy", error.message)
    }

    @Test
    fun reportsAValueWithoutATextFormAsAnIllegalStateException() {
        // An object without a prototype has no toString, so JavaScript cannot turn it into text.
        val error = withCrypto("a source that throws an object without a prototype") {
            assertFailsWith<IllegalStateException> { randomBytes(16) }
        }

        assertEquals("crypto.getRandomValues failed: a value that has no text form", error.message)
    }
}

/**
 * Makes `globalThis.crypto` what [kind] names, and keeps the real property for [restoreCrypto]:
 *
 * - `undefined`, `null` or `an empty object`
 * - `a getter that throws`: reading `globalThis.crypto` throws an `Error`
 * - `a scripted source`: its `getRandomValues` writes the bytes 3, 10, 17 and so on, continues
 *   that sequence in the next request, and keeps each array it got for [scriptedRequests]. It
 *   returns nothing, where a real one returns the array: `randomBytes` must not need the result.
 * - `a source that throws an Error`: its `getRandomValues` throws an `Error` with the message
 *   `no entropy`
 * - `a source that throws a string`: its `getRandomValues` throws the string `no entropy`
 * - `a source that throws an object without a prototype`: its `getRandomValues` throws
 *   `Object.create(null)`
 */
private fun replaceCrypto(kind: String) {
    js(
        """(function () {
            globalThis.eukleisTestSavedCrypto = Object.getOwnPropertyDescriptor(globalThis, 'crypto');
            var requests = [];
            var next = 0;
            globalThis.eukleisTestRequests = requests;
            var scripted = {
                getRandomValues: function (array) {
                    if (kind === 'a source that throws an Error') { throw new Error('no entropy'); }
                    if (kind === 'a source that throws a string') { throw 'no entropy'; }
                    if (kind === 'a source that throws an object without a prototype') { throw Object.create(null); }
                    requests.push(array);
                    for (var i = 0; i < array.length; i++) { array[i] = (next * 7 + 3) & 0xff; next++; }
                }
            };
            if (kind === 'a getter that throws') {
                Object.defineProperty(globalThis, 'crypto', { get: function () { throw new Error('no crypto'); }, configurable: true });
                return;
            }
            var value = kind === 'undefined' ? undefined : kind === 'null' ? null : kind === 'an empty object' ? {} : scripted;
            Object.defineProperty(globalThis, 'crypto', { value: value, configurable: true, writable: true });
        })()""",
    )
}

/** The size of each array that the scripted source got, and whether it holds only zeros now. */
private fun scriptedRequests(): String =
    js(
        """globalThis.eukleisTestRequests.map(function (array) {
            var wiped = array.every(function (byte) { return byte === 0; });
            return array.length + ' bytes, ' + (wiped ? 'wiped' : 'not wiped');
        }).join('; ')""",
    )

private fun restoreCrypto() {
    js(
        """(function () {
            var saved = globalThis.eukleisTestSavedCrypto;
            delete globalThis.eukleisTestSavedCrypto;
            delete globalThis.eukleisTestRequests;
            if (saved === undefined) { delete globalThis.crypto; } else { Object.defineProperty(globalThis, 'crypto', saved); }
        })()""",
    )
}
