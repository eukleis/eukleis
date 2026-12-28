package dev.eukleis.testkit

import kotlin.test.Test
import kotlin.test.assertEquals

/** Reads the vector files that `testkit/build.gradle.kts` declares, on every target. */
class VectorFileTest {
    @Test
    fun readsTheCasesOfAnRspFileWithTheirGroupParameter() {
        val cases = sha256ShortMsg.cases

        assertEquals("nist-cavp/SHA256ShortMsg.rsp", sha256ShortMsg.path)
        assertEquals(65, cases.size)
        assertEquals("line 8", cases.first().id)
        assertEquals("0", cases.first()["Len"])
        assertEquals("00", cases.first()["Msg"])
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", cases.first()["MD"])
        assertEquals("line 264", cases.last().id)
        assertEquals("42e61e174fbb3897d6dd6cef3dd2802fe67b331953b06114a65c772859dfc1aa", cases.last()["MD"])
        assertEquals("32", cases.last()["L"])
    }

    @Test
    fun readsAWycheproofFileThatSpansSeveralStringConstants() {
        val first = hmacSha256Wycheproof.cases.first()

        assertEquals(174, hmacSha256Wycheproof.cases.size)
        assertEquals(listOf(81, 81, 3, 3, 3, 3), hmacSha256Wycheproof.groups.map { it.cases.size })
        assertEquals("tcId 1", first.id)
        assertEquals("empty message", first["comment"])
        assertEquals("Pseudorandom", first["flags"])
        assertEquals("", first["msg"])
        assertEquals("b175b57d89ea6cb606fb3363f2538abd73a4c00b4a1386905bac809004cf1933", first["tag"])
        assertEquals("valid", first["result"])
        assertEquals("256", first["tagSize"])
        assertEquals("google-wycheproof", first["source.name"])
        assertEquals("tcId 174", hmacSha256Wycheproof.cases.last().id)
    }

    @Test
    fun namesTheCasesOfACsvFileAfterTheIdColumn() {
        val case = bip340.cases[5]

        assertEquals(19, bip340.cases.size)
        assertEquals("index 5", case.id)
        assertEquals("", case["secret key"])
        assertEquals("EEFDEA4CDB677750A420FEE807EACF21EB9898AE79B9768766E4FAA04A2D4A34", case["public key"])
        assertEquals("FALSE", case["verification result"])
        assertEquals("public key not on the curve", case["comment"])
    }

    @Test
    fun holdsOnlyTheCasesThatMeetTheConditionsOfTheBuildScript() {
        val cases = aes256GcmDecrypt.cases

        assertEquals(375, cases.size)
        assertEquals(25, aes256GcmDecrypt.groups.size)
        assertEquals(setOf("96"), cases.map { it["IVlen"] }.toSet())
        assertEquals(setOf("128"), cases.map { it["Taglen"] }.toSet())
        assertEquals("line 13", cases.first().id)
        assertEquals(191, cases.count { it.getOrNull("FAIL") != null })
    }

    @Test
    fun keepsEveryCharacterOfAValue() {
        assertEquals(
            mapOf(
                "id plain" to "Just text 0-9 _-.:/()+",
                "id punctuation" to "50% of \$x = \"a,b;c\\n\" & <tag> 'q' `t` {y} [z] #!?@^~|*",
                "id unicode" to "caf\u00e9 \u6f22\u5b57 \ud83d\ude00",
                "id blank" to "",
                "id multiline" to "first line\nsecond\tline",
            ),
            oddCharacters.cases.associate { it.id to it["text"] },
        )
    }
}
