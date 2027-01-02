@file:OptIn(ExperimentalForeignApi::class, NativeRuntimeApi::class)

package dev.eukleis.testkit

import dev.eukleis.testkit.leftovers.EUKLEIS_REGISTERS_SIZE
import dev.eukleis.testkit.leftovers.EUKLEIS_STACK_SIZE
import dev.eukleis.testkit.leftovers.eukleis_clear_leftovers
import dev.eukleis.testkit.leftovers.eukleis_read_leftovers
import kotlin.native.runtime.GC
import kotlin.native.runtime.NativeRuntimeApi
import kotlin.random.Random
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.pin

/**
 * Where a C function has left bytes that depend on a secret. Each number is a block of 16 bytes: of
 * the vector registers in their order, or of the stack, counted from the caller of the function.
 */
public data class Leftovers(val registers: Set<Int>, val stack: Set<Int>)

public val noLeftovers: Leftovers = Leftovers(emptySet(), emptySet())

/**
 * An array whose address is ready before the call of a C function. `refTo` would make a new object
 * in each call, and the address of that object would be left on the stack.
 */
public class Buffer(size: Int) {
    public val bytes: ByteArray = ByteArray(size)
    public val start: CPointer<ByteVar> = bytes.pin().addressOf(0)
}

private const val RUNS = 16

/**
 * Calls [function] [RUNS] times, with new random bytes in [secrets] each time, and compares what the
 * calls leave. [function] must do the same with each secret, and must not make an object.
 */
public fun leftoversOf(vararg secrets: Buffer, function: () -> Unit): Leftovers {
    val random = Random(1)
    val registers = Buffer(EUKLEIS_REGISTERS_SIZE)
    val stack = Buffer(EUKLEIS_STACK_SIZE)
    // The garbage collector can stop the program between two calls of C, and then it writes to the
    // stack. So let it finish first. Without this line, a test fails now and then on a busy computer.
    GC.collect()
    val copies = List(RUNS) {
        for (secret in secrets) random.nextBytes(secret.bytes)
        eukleis_clear_leftovers()
        function()
        eukleis_read_leftovers(registers.start, stack.start)
        Pair(registers.bytes.copyOf(), stack.bytes.copyOf())
    }
    return Leftovers(blocksThatDiffer(copies.map { it.first }), blocksThatDiffer(copies.map { it.second }))
}

// A byte that depends on a secret has a new value in nearly every run. If the garbage collector still
// stops a few of the runs, that gives a few other values.
private fun blocksThatDiffer(copies: List<ByteArray>): Set<Int> =
    copies[0].indices.filter { index -> copies.distinctBy { it[index] }.size > RUNS / 2 }.map { it / 16 }.toSet()
