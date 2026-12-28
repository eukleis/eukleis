package dev.eukleis.testkit

import java.security.MessageDigest
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Runs the vector files against the algorithms of the JDK.
 *
 * The JDK shares no code with the converter or with [VectorFile]. When it agrees with every case,
 * the cases reached the test as the published files state them.
 */
class JdkCrossCheckTest {
    @Test
    fun sha256OfTheJdkMatchesTheNistShortMessages() {
        sha256ShortMsg.forEachCase { case ->
            // The file writes the empty message as the byte 00 with a length of 0 bits.
            val message = case.bytes("Msg").copyOf(case.int("Len") / 8)

            assertContentEquals(case.bytes("MD"), MessageDigest.getInstance("SHA-256").digest(message))
        }
    }

    @Test
    fun hmacSha256OfTheJdkAcceptsOnlyTheValidWycheproofTags() {
        hmacSha256Wycheproof.forEachCase { case ->
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(case.bytes("key"), "HmacSHA256"))
            val tag = mac.doFinal(case.bytes("msg")).copyOf(case.int("tagSize") / 8)

            assertEquals(case["result"] == "valid", tag.contentEquals(case.bytes("tag")), case["comment"])
        }
    }

    @Test
    fun aes256GcmOfTheJdkDecryptsTheNistCasesAndRejectsTheOnesMarkedFail() {
        aes256GcmDecrypt.forEachCase { case ->
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(case.bytes("Key"), "AES"), GCMParameterSpec(128, case.bytes("IV")))
            cipher.updateAAD(case.bytes("AAD"))

            val plaintext = try {
                cipher.doFinal(case.bytes("CT") + case.bytes("Tag"))
            } catch (_: AEADBadTagException) {
                null
            }

            if ("FAIL" in case) {
                assertEquals(null, plaintext?.toList(), "the JDK accepted a tag that the file marks as wrong")
            } else {
                assertTrue(plaintext != null, "the JDK rejected the tag")
                assertContentEquals(case.bytes("PT"), plaintext)
            }
        }
    }
}
