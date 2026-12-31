package dev.eukleis.hashes

import dev.eukleis.testkit.hex
import kotlin.test.Test
import kotlin.test.assertContentEquals

/** The code that counts the bytes is the same on every target, and the JVM hashes this message fast enough. */
class Sha512LongMessageTest {
    // The number of bytes does not fit in an Int from 2 GiB on, nor the number of bits from 256 MiB on.
    @Test
    fun digestMatchesForAMessageOfMoreThan2GiB() {
        val mebibyte = ByteArray(1 shl 20) { 'a'.code.toByte() }
        val hash = Sha512()

        repeat(2_049) { hash.update(mebibyte) }

        // From OpenSSL: the same bytes piped to openssl dgst -sha512.
        val digest = hex(
            "dcaf789751e6cceb 7bf43b03bae9b269 4a7e37d016b6f5d8 5d414a2c32adde89 " +
                "09f4a573581f7360 99662273bd5a9e65 0296882f2f2cdd52 68b597d53eeea4f9",
        )
        assertContentEquals(digest, hash.digest())
    }
}
