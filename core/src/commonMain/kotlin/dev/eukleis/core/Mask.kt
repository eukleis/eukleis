package dev.eukleis.core

import kotlin.jvm.JvmSynthetic

/**
 * One number, which is always 0. It is in an array so that the compiler has to read it. A variable
 * does not do: when nothing writes it, LLVM puts its value into the code, even with `@Volatile`.
 */
private val zero = IntArray(1)

/**
 * A number with all bits set when [condition] is 1, and 0 when it is 0.
 *
 * Every mask for a secret condition has to come from here. The only other masks are those of the
 * hex functions, which the check below covers too. With `-condition` as the mask, LLVM
 * knows that there are only two masks. It compiled `x xor (mask and (x xor y))` to a read of
 * either x or y, and `x or (y and mask)` to a branch around the read of y. Both show the
 * condition to whoever measures the time or watches the cache. With [zero] in the mask, LLVM
 * computes with both numbers.
 *
 * No test of a result notices the difference. The `constanttime` module does: CI runs it under
 * Valgrind, which reports such a read or branch in the machine code for Linux.
 *
 * The code says `0 - x` and not `-x` because of JS. There `-x` is -0 for 0, which V8 does not store
 * as an integer. Until V8 has optimized the function, that takes longer than the -1 for 1. No check
 * in this repository notices this.
 */
@InternalEukleisApi
@JvmSynthetic
public fun maskOf(condition: Int): Int = 0 - (condition xor zero[0])
