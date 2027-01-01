package dev.eukleis.ciphers

import kotlin.test.Test

class XChaCha20Poly1305Test {
    @Test
    fun theMessageOfTheDraftMatches() {
        draftXChaCha20Poly1305.forEachCase { case -> assertMatches(case, XChaCha20Poly1305(case.bytes("Key"))) }
    }

    @Test
    fun theMessagesOfWycheproofGetTheirResults() {
        assertWycheproof(xChaCha20Poly1305Wycheproof, 24..24, valid = 246, ::XChaCha20Poly1305)
    }
}
