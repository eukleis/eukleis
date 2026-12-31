package dev.eukleis.curves

import dev.eukleis.curves.weierstrass.DIGITS
import dev.eukleis.curves.weierstrass.LARGEST_DIGIT
import dev.eukleis.testkit.HeapDump

/** The arrays of signed digits, which a multiplication makes from its scalar. */
internal fun HeapDump.digits(): List<List<Int>> =
    // Other code in the JVM can leave arrays of the same size with other numbers.
    intArrays(DIGITS).filter { digits -> digits.all { it in 1 - LARGEST_DIGIT..LARGEST_DIGIT } }
