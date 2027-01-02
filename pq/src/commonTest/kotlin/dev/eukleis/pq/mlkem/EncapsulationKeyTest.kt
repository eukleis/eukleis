package dev.eukleis.pq.mlkem

import dev.eukleis.core.bytesToHex
import dev.eukleis.pq.mlKem1024EncapsulationWycheproof
import dev.eukleis.pq.mlKem512EncapsulationWycheproof
import dev.eukleis.pq.mlKem768EncapsulationWycheproof
import dev.eukleis.pq.mlKemAcvp
import dev.eukleis.testkit.VectorCase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class EncapsulationKeyTest {
    private val wycheproof = listOf(mlKem512EncapsulationWycheproof, mlKem768EncapsulationWycheproof, mlKem1024EncapsulationWycheproof)

    private fun keyOf(case: VectorCase) = EncapsulationKey(parametersOf(case), case.bytes("ek"))

    @Test
    fun theEncapsulationsOfNistMatch() {
        mlKemAcvp.forEachCase({ it["function"] == "encapsulation" }) { case ->
            val encapsulation = keyOf(case).encapsulate(case.bytes("m"))

            assertEquals(case["k"].lowercase(), bytesToHex(encapsulation.sharedSecret))
            assertEquals(case["c"].lowercase(), bytesToHex(encapsulation.ciphertext))
        }
    }

    @Test
    fun theEncapsulationsOfWycheproofMatch() {
        for (file in wycheproof) {
            file.forEachCase({ it["result"] == "valid" }) { case ->
                val encapsulation = keyOf(case).encapsulate(case.bytes("m"))

                assertEquals(case["K"], bytesToHex(encapsulation.sharedSecret))
                assertEquals(case["c"], bytesToHex(encapsulation.ciphertext))
            }
        }
    }

    // FIPS 203 asks for two checks of a key, its length and the size of its numbers.
    @Test
    fun theKeysThatWycheproofRefusesAreRefused() {
        for (file in wycheproof) {
            file.forEachCase({ it["result"] == "invalid" }) { case ->
                val parameters = parametersOf(case)
                val size = case["ek"].length / 2
                val expected = if (size == parameters.encapsulationKeySize) {
                    "the public key holds a number of 3329 or more"
                } else {
                    "a public key of ${parameters.name} has ${parameters.encapsulationKeySize} bytes, not $size"
                }
                assertEquals(expected, assertFailsWith<IllegalArgumentException> { keyOf(case) }.message)
            }
        }
    }

    @Test
    fun theKeyChecksOfNistMatch() {
        mlKemAcvp.forEachCase({ it["function"] == "encapsulationKeyCheck" }) { case ->
            val failure = runCatching { keyOf(case) }.exceptionOrNull()

            assertEquals(if (case["testPassed"] == "true") null else "the public key holds a number of 3329 or more", failure?.message)
        }
    }

    // The first use of a key computes its matrix and its hash, and later uses take the stored ones.
    @Test
    fun aKeyIsTheSameAfterItsUse() {
        val case = mlKemAcvp.cases.first { it["function"] == "encapsulation" }
        val key = keyOf(case)
        val message = case.bytes("m")

        val results = List(3) { key.encapsulate(message) }

        assertEquals(List(3) { case["k"].lowercase() }, results.map { bytesToHex(it.sharedSecret) })
        assertEquals(List(3) { case["c"].lowercase() }, results.map { bytesToHex(it.ciphertext) })
        assertEquals(case["m"].lowercase(), bytesToHex(message), "the message of the caller")
        assertEquals(case["ek"].lowercase(), bytesToHex(key.bytes))
    }
}

internal fun parametersOf(case: VectorCase): ParameterSet =
    listOf(ParameterSet.ML_KEM_512, ParameterSet.ML_KEM_768, ParameterSet.ML_KEM_1024).single { it.name == case["parameterSet"] }
