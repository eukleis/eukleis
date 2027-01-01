package dev.eukleis.curves.modular

import dev.eukleis.core.bytesToHex
import dev.eukleis.curves.modularLimbs
import dev.eukleis.curves.modularNumbers
import dev.eukleis.curves.modularPairs
import dev.eukleis.testkit.VectorCase
import dev.eukleis.testkit.VectorFile
import dev.eukleis.testkit.hex
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The tests of what every [ModularInteger] does. Each class of such numbers has a test class that
 * extends this one.
 *
 * The expected values come from Python: `src/commonTest/vectors/modular_arithmetic.py` writes them.
 *
 * @param modulus the name of the modulus in the vector files
 */
internal abstract class ModularIntegerTest<E : ModularInteger<E>>(private val modulus: String) {
    /** A new number, which is 0. */
    protected abstract fun zero(): E

    /** The number that 32 bytes hold, or null when it is not below the modulus. */
    protected abstract fun fromBytes(bytes: ByteArray, offset: Int = 0): E?

    /** Runs [test] on the cases of this modulus. */
    protected fun VectorFile.forEachCaseOfModulus(where: (VectorCase) -> Boolean = { true }, test: (VectorCase) -> Unit) {
        forEachCase({ it["modulus"] == modulus && where(it) }, test)
    }

    protected fun number(case: VectorCase, name: String): E = assertNotNullNumber(fromBytes(case.bytes(name)), name)

    protected fun hexOf(number: E): String = bytesToHex(number.toBytes())

    protected fun isBelowModulus(case: VectorCase): Boolean = case["number"] == case["reduced"]

    private fun assertNotNullNumber(number: E?, name: String): E = number ?: throw AssertionError("$name was refused")

    @Test
    fun aNumberBelowTheModulusKeepsItsBytes() {
        modularNumbers.forEachCaseOfModulus(::isBelowModulus) { case ->
            assertEquals(case["number"], hexOf(number(case, "number")))
        }
    }

    @Test
    fun aNumberFromTheModulusOnIsRefused() {
        modularNumbers.forEachCaseOfModulus({ !isBelowModulus(it) }) { case ->
            assertNull(fromBytes(case.bytes("number")))
        }
    }

    @Test
    fun aNumberIsReadFromAnOffset() {
        modularNumbers.forEachCaseOfModulus(::isBelowModulus) { case ->
            val bytes = hex("ff") + case.bytes("number") + hex("ffff")

            assertEquals(case["number"], hexOf(checkNotNull(fromBytes(bytes, 1))))
        }
    }

    @Test
    fun readingFailsWhen32BytesDoNotFit() {
        for ((size, offset) in listOf(0 to 0, 31 to 0, 32 to 1, 32 to -1, 64 to 33, 32 to Int.MAX_VALUE)) {
            assertFailsWith<IndexOutOfBoundsException>("$size bytes from $offset") { fromBytes(ByteArray(size), offset) }
        }
    }

    @Test
    fun aNewNumberIsZero() {
        assertContentEquals(ByteArray(32), zero().toBytes())
    }

    @Test
    fun sumsDifferencesAndProductsMatch() {
        modularPairs.forEachCaseOfModulus { case ->
            assertResults(case, number(case, "a"), number(case, "b"))
        }
    }

    @Test
    fun theLargestLimbsGiveRightResultsAndSmallerLimbs() {
        modularLimbs.forEachCaseOfModulus { case ->
            val a = withLimbs(case.bytes("aLimbs"))
            val b = withLimbs(case.bytes("bLimbs"))

            assertEquals(case["a"], hexOf(a), "a")
            assertResults(case, a, b)

            assertEquals(1, a.isEqualTo(number(case, "a")), "a equals its reduced form")
            assertEquals(if (case["a"].all { it == '0' }) 1 else 0, a.isZero(), "a is zero")
            assertEquals(case["a"].last().digitToInt(16) and 1, a.isOdd(), "a is odd")
        }
    }

    @Test
    fun aResultCanReplaceAnOperand() {
        modularPairs.forEachCaseOfModulus { case ->
            for ((name, operation) in operations()) {
                val overA = number(case, "a")
                operation(overA, overA, number(case, "b"))
                assertEquals(case[name], hexOf(overA), "$name over a")

                val overB = number(case, "b")
                operation(overB, number(case, "a"), overB)
                assertEquals(case[name], hexOf(overB), "$name over b")
            }
        }
    }

    @Test
    fun negationsSquaresAndInversesMatch() {
        modularNumbers.forEachCaseOfModulus(::isBelowModulus) { case ->
            val a = number(case, "number")
            val result = zero()

            result.setToNegation(a)
            assertEquals(case["negation"], hexOf(result), "negation")
            assertLimbsInBounds(result)
            result.setToSquare(a)
            assertEquals(case["square"], hexOf(result), "square")
            assertLimbsInBounds(result)
            result.setToInverse(a)
            assertEquals(case["inverse"], hexOf(result), "inverse")
            assertLimbsInBounds(result)
            assertEquals(case["number"], hexOf(a), "the operand")

            a.setToInverse(a)
            assertEquals(case["inverse"], hexOf(a), "inverse over the operand")
        }
    }

    @Test
    fun oneIsOne() {
        val one = number(1)
        val result = numberOfOnes()
        result.setToOne()

        assertEquals(hexOf(one), hexOf(result))
        assertLimbsInBounds(result)
    }

    // The sums that this test compares with match the vectors in the tests above.
    @Test
    fun smallMultiplesAreRepeatedSums() {
        modularLimbs.forEachCaseOfModulus { case ->
            val a = withLimbs(case.bytes("aLimbs"))
            val sum = zero()

            for (factor in 0..4) {
                val result = numberOfOnes()
                result.setToMultiple(a, factor)
                assertEquals(hexOf(sum), hexOf(result), "$factor times a")
                assertLimbsInBounds(result)
                sum.setToSum(sum, a)
            }

            sum.setToMultiple(a, 3)
            a.setToMultiple(a, 3)
            assertEquals(hexOf(sum), hexOf(a), "3 times a over a")
        }
    }

    // The products that this test compares with match the vectors in the tests above.
    @Test
    fun largeMultiplesAreProducts() {
        // The constants of curve25519 and curve448, and the smallest and the largest factor.
        for (factor in listOf(0, 1, 39081, 121665, 0x20000)) {
            val sameFactor = checkNotNull(fromBytes(hex(factor.toString(16).padStart(64, '0'))))

            modularLimbs.forEachCaseOfModulus { case ->
                val a = withLimbs(case.bytes("aLimbs"))
                val product = zero()
                product.setToProduct(a, sameFactor)

                val result = numberOfOnes()
                result.setToLargeMultiple(a, factor)
                assertEquals(hexOf(product), hexOf(result), "$factor times a")
                assertLimbsInBounds(result)

                a.setToLargeMultiple(a, factor)
                assertEquals(hexOf(product), hexOf(a), "$factor times a over a")
            }
        }
    }

    @Test
    fun aConditionDecidesWhetherTwoNumbersAreSwapped() {
        modularLimbs.forEachCaseOfModulus { case ->
            val a = withLimbs(case.bytes("aLimbs"))
            val b = withLimbs(case.bytes("bLimbs"))
            val limbsOfA = a.limbs.copyOf()
            val limbsOfB = b.limbs.copyOf()

            a.swapIf(0, b)
            assertContentEquals(limbsOfA, a.limbs, "a without a swap")
            assertContentEquals(limbsOfB, b.limbs, "b without a swap")
            a.swapIf(1, b)
            assertContentEquals(limbsOfB, a.limbs, "a after a swap")
            assertContentEquals(limbsOfA, b.limbs, "b after a swap")
        }
    }

    @Test
    fun aConditionDecidesWhetherANumberIsReplaced() {
        modularLimbs.forEachCaseOfModulus { case ->
            val a = withLimbs(case.bytes("aLimbs"))
            val b = withLimbs(case.bytes("bLimbs"))
            val limbsOfA = a.limbs.copyOf()
            val limbsOfB = b.limbs.copyOf()

            a.setToIf(0, b)
            assertContentEquals(limbsOfA, a.limbs, "kept")
            a.setToIf(1, b)
            assertContentEquals(limbsOfB, a.limbs, "replaced")
            assertContentEquals(limbsOfB, b.limbs, "the other number")
        }
    }

    @Test
    fun comparisonsMatch() {
        modularPairs.forEachCaseOfModulus { case ->
            val a = number(case, "a")

            assertEquals(if (case["a"] == case["b"]) 1 else 0, a.isEqualTo(number(case, "b")), "a equals b")
            assertEquals(if (case["a"].all { it == '0' }) 1 else 0, a.isZero(), "a is zero")
            assertEquals(case["a"].last().digitToInt(16) and 1, a.isOdd(), "a is odd")
        }
    }

    @Test
    fun aCopyDoesNotChangeWithItsOriginal() {
        modularNumbers.forEachCaseOfModulus(::isBelowModulus) { case ->
            val original = number(case, "number")
            val copy = zero()
            copy.setTo(original)
            original.clear()

            assertEquals(case["number"], hexOf(copy))
            assertTrue(original.limbs.all { it == 0 }, "clear leaves ${original.limbs.toList()}")
        }
    }

    private fun operations(): List<Pair<String, (E, E, E) -> Unit>> = listOf(
        "sum" to { result, a, b -> result.setToSum(a, b) },
        "difference" to { result, a, b -> result.setToDifference(a, b) },
        "product" to { result, a, b -> result.setToProduct(a, b) },
    )

    /** Checks the three operations with two operands, and that they leave the operands as they were. */
    private fun assertResults(case: VectorCase, a: E, b: E) {
        val limbsOfA = a.limbs.copyOf()
        val limbsOfB = b.limbs.copyOf()

        for ((name, operation) in operations()) {
            val result = zero()
            operation(result, a, b)
            assertEquals(case[name], hexOf(result), name)
            assertLimbsInBounds(result)
        }

        assertContentEquals(limbsOfA, a.limbs)
        assertContentEquals(limbsOfB, b.limbs)
    }

    /** Checks the bounds that the KDoc of [ModularInteger.limbs] gives. */
    protected fun assertLimbsInBounds(number: E) {
        val limbs = number.limbs
        assertEquals(10, limbs.size)
        for (index in 0..8) assertTrue(limbs[index] in 0..0x400000f, "limb $index is ${limbs[index]}")
        assertTrue(limbs[9] in 0..0x4fffff, "limb 9 is ${limbs[9]}")
    }

    private fun number(value: Byte): E = checkNotNull(fromBytes(ByteArray(31) + value))

    /** A number with no limb that is 0, which a result has to replace. */
    private fun numberOfOnes(): E = zero().also { it.limbs.fill(1) }

    /** A number with the limbs that [bytes] hold, four bytes for each. */
    private fun withLimbs(bytes: ByteArray): E {
        val number = zero()
        for (index in 0..9) {
            number.limbs[index] = bytes.sliceArray(4 * index until 4 * index + 4)
                .fold(0) { value, byte -> (value shl 8) or (byte.toInt() and 0xff) }
        }
        assertLimbsInBounds(number)
        return number
    }
}
