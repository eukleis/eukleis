// Kotlin marks the JavaScript interop that js and wasmJs share as experimental.
@file:OptIn(ExperimentalWasmJsInterop::class)

package dev.eukleis.core

// A browser refuses a getRandomValues call for more than 65,536 bytes, and Node.js does the same.
private const val MAX_BYTES_PER_CALL = 65_536

internal actual fun fillRandom(bytes: ByteArray) {
    if (!hasGetRandomValues()) {
        error("this JavaScript runtime has no crypto.getRandomValues, the only random source that randomBytes uses")
    }
    readFully(bytes.size, MAX_BYTES_PER_CALL) { offset, length ->
        // Wasm code cannot hand its own memory to JavaScript, so the bytes arrive in a JavaScript
        // array and are copied from there.
        val chunk = newChunk(length)
        val failure = fillChunk(chunk)
        check(failure == null) { "crypto.getRandomValues failed: $failure" }
        for (index in 0 until length) bytes[offset + index] = byteAt(chunk, index)
        wipe(chunk)
        length
    }
}

/** False too when reading `crypto` throws, as it does in Node.js built without OpenSSL. */
private fun hasGetRandomValues(): Boolean =
    js(
        """(function () {
            try {
                return typeof globalThis.crypto === 'object' && globalThis.crypto !== null &&
                    typeof globalThis.crypto.getRandomValues === 'function';
            } catch (e) {
                return false;
            }
        })()""",
    )

private fun newChunk(length: Int): JsAny = js("new Int8Array(length)")

/**
 * Fills [chunk] in place. The result of getRandomValues is the same array, and nothing reads it.
 *
 * Returns null, or the text of what getRandomValues threw. JavaScript catches it here because it
 * can throw a value of any type, and Kotlin/JS catches only an `Error` as a `Throwable`. Turning
 * the value into text can throw as well, for an object without a prototype.
 */
private fun fillChunk(chunk: JsAny): String? =
    js(
        """(function () {
            try {
                globalThis.crypto.getRandomValues(chunk);
                return null;
            } catch (e) {
                try { return String(e); } catch (e2) { return 'a value that has no text form'; }
            }
        })()""",
    )

private fun byteAt(chunk: JsAny, index: Int): Byte = js("chunk[index]")

/** Overwrites the JavaScript copy, which would otherwise stay in memory until it is collected. */
private fun wipe(chunk: JsAny) {
    js("chunk.fill(0)")
}
