package dev.eukleis.curves.modular

/**
 * One number, which is always 0. It is in an array so that the compiler has to read it. A variable
 * does not do: when nothing writes it, LLVM puts its value into the code, even with `@Volatile`.
 */
private val zero = IntArray(1)

/**
 * A number with all bits set when [condition] is 1, and 0 when it is 0.
 *
 * Every mask for a secret condition has to come from here. With `-condition` as the mask, LLVM
 * knows that there are only two masks. It compiled `x xor (mask and (x xor y))` to a read of
 * either x or y, and `x or (y and mask)` to a branch around the read of y. Both show the
 * condition to whoever measures the time or watches the cache. With [zero] in the mask, LLVM
 * computes with both numbers.
 *
 * No test of a result notices the difference. After a change here, read the machine code.
 */
internal fun maskOf(condition: Int): Int = -(condition xor zero[0])
