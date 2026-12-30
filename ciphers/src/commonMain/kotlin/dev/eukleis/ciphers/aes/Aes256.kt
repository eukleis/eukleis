@file:OptIn(InternalEukleisApi::class)

package dev.eukleis.ciphers.aes

import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.core.readIntLE

/** The number of rounds of AES with a key of 32 bytes. */
private const val ROUNDS = 14

/**
 * The encryption of blocks with AES-256, which FIPS 197 defines.
 *
 * Software often takes the S-box of AES from a table. The time of such a read depends on what the
 * cache of the processor holds, so it tells other programs something about the key. This code has
 * no table. It puts bit i of all bytes into word i, and computes the S-box with logic operations,
 * which work on all bytes at once. The key schedule does the same.
 *
 * An object never changes, so several threads can use it at the same time.
 *
 * @param key 32 bytes
 */
internal class Aes256(key: ByteArray) {
    /** The 8 words of the key of round 0, then those of round 1, and so on. */
    private val roundKeys = Words(8 * (ROUNDS + 1))

    init {
        val columns = expandKey(key)
        val blocks = IntArray(4 * blocksPerState)
        val state = Words(8)
        for (round in 0..ROUNDS) {
            // Each block needs the same key.
            for (index in blocks.indices) blocks[index] = columns[4 * round + index % 4]
            load(blocks, state)
            transpose(state)
            for (index in 0 until 8) roundKeys[8 * round + index] = state[index]
        }
        columns.fill(0)
        blocks.fill(0)
        state.clear()
    }

    /**
     * Encrypts [blocks] in place: [blocksPerState] blocks of four numbers. Each number holds 4
     * bytes, with the first one as the lowest.
     *
     * [state] is an array of 8 words for the computation. The caller overwrites it when it is done,
     * because the words tell the encrypted blocks.
     */
    fun encrypt(blocks: IntArray, state: Words) {
        load(blocks, state)
        transpose(state)
        // Between the rounds, the words stay in variables. With the array, this took up to 18 % longer.
        var q0 = state[0] xor roundKeys[0]
        var q1 = state[1] xor roundKeys[1]
        var q2 = state[2] xor roundKeys[2]
        var q3 = state[3] xor roundKeys[3]
        var q4 = state[4] xor roundKeys[4]
        var q5 = state[5] xor roundKeys[5]
        var q6 = state[6] xor roundKeys[6]
        var q7 = state[7] xor roundKeys[7]
        var at = 8
        while (at < 8 * ROUNDS) {
            substitute(q0, q1, q2, q3, q4, q5, q6, q7) { s0, s1, s2, s3, s4, s5, s6, s7 ->
                mixColumns(
                    shiftRows(s0), shiftRows(s1), shiftRows(s2), shiftRows(s3),
                    shiftRows(s4), shiftRows(s5), shiftRows(s6), shiftRows(s7),
                ) { m0, m1, m2, m3, m4, m5, m6, m7 ->
                    q0 = m0 xor roundKeys[at]
                    q1 = m1 xor roundKeys[at + 1]
                    q2 = m2 xor roundKeys[at + 2]
                    q3 = m3 xor roundKeys[at + 3]
                    q4 = m4 xor roundKeys[at + 4]
                    q5 = m5 xor roundKeys[at + 5]
                    q6 = m6 xor roundKeys[at + 6]
                    q7 = m7 xor roundKeys[at + 7]
                }
            }
            at += 8
        }
        // The last round does not mix the columns.
        substitute(q0, q1, q2, q3, q4, q5, q6, q7) { s0, s1, s2, s3, s4, s5, s6, s7 ->
            state[0] = shiftRows(s0) xor roundKeys[at]
            state[1] = shiftRows(s1) xor roundKeys[at + 1]
            state[2] = shiftRows(s2) xor roundKeys[at + 2]
            state[3] = shiftRows(s3) xor roundKeys[at + 3]
            state[4] = shiftRows(s4) xor roundKeys[at + 4]
            state[5] = shiftRows(s5) xor roundKeys[at + 5]
            state[6] = shiftRows(s6) xor roundKeys[at + 6]
            state[7] = shiftRows(s7) xor roundKeys[at + 7]
        }
        transpose(state)
        store(state, blocks)
    }
}

/** The 60 columns of the round keys, by KEYEXPANSION of FIPS 197. */
private fun expandKey(key: ByteArray): IntArray {
    val columns = IntArray(4 * (ROUNDS + 1))
    for (index in 0 until 8) columns[index] = key.readIntLE(4 * index)

    val blocks = IntArray(4 * blocksPerState)
    val state = Words(8)
    for (index in 8 until columns.size) {
        var column = columns[index - 1]
        if (index % 4 == 0) {
            // The S-box for the bytes of one column. The rest of the state is not used.
            blocks[0] = column
            load(blocks, state)
            transpose(state)
            substitute(state[0], state[1], state[2], state[3], state[4], state[5], state[6], state[7]) { s0, s1, s2, s3, s4, s5, s6, s7 ->
                state[0] = s0
                state[1] = s1
                state[2] = s2
                state[3] = s3
                state[4] = s4
                state[5] = s5
                state[6] = s6
                state[7] = s7
            }
            transpose(state)
            store(state, blocks)
            column = blocks[0]
        }
        // The round constant is a power of 2 up to 2^6 here.
        if (index % 8 == 0) column = column.rotateRight(8) xor (1 shl (index / 8 - 1))
        columns[index] = columns[index - 8] xor column
    }
    blocks.fill(0)
    state.clear()
    return columns
}

/**
 * For each of the 8 bytes in a word: bit j of the byte in word i changes places with bit i of the
 * byte in word j. Two calls change nothing.
 */
private fun transpose(state: Words) {
    val everySecondBit = repeated(0x55)
    swapBits(state, 0, 1, 1, everySecondBit)
    swapBits(state, 2, 3, 1, everySecondBit)
    swapBits(state, 4, 5, 1, everySecondBit)
    swapBits(state, 6, 7, 1, everySecondBit)
    val everySecondPair = repeated(0x33)
    swapBits(state, 0, 2, 2, everySecondPair)
    swapBits(state, 1, 3, 2, everySecondPair)
    swapBits(state, 4, 6, 2, everySecondPair)
    swapBits(state, 5, 7, 2, everySecondPair)
    val everySecondHalf = repeated(0x0f)
    swapBits(state, 0, 4, 4, everySecondHalf)
    swapBits(state, 1, 5, 4, everySecondHalf)
    swapBits(state, 2, 6, 4, everySecondHalf)
    swapBits(state, 3, 7, 4, everySecondHalf)
}

/** The bits of word [low] at [mask], [shift] places higher, change places with the bits of word [high] at [mask]. */
private fun swapBits(state: Words, low: Int, high: Int, shift: Int, mask: Word) {
    val difference = ((state[low] ushr shift) xor state[high]) and mask
    state[high] = state[high] xor difference
    state[low] = state[low] xor (difference shl shift)
}

/**
 * MIXCOLUMNS of FIPS 197: 2a + 3b + c + d for each byte a, where b, c and d are the bytes in the
 * rows below it. Word ai holds bit i of all bytes, and [result] gets the new words in that order.
 *
 * The sum is 2(a + b) + b + (c + d), in the field with 256 elements. To double a byte, each bit
 * moves one place up, and the highest one goes to bits 0, 1, 3 and 4.
 */
private inline fun mixColumns(
    a0: Word, a1: Word, a2: Word, a3: Word, a4: Word, a5: Word, a6: Word, a7: Word,
    result: (m0: Word, m1: Word, m2: Word, m3: Word, m4: Word, m5: Word, m6: Word, m7: Word) -> Unit,
) {
    val b0 = nextRow(a0)
    val b1 = nextRow(a1)
    val b2 = nextRow(a2)
    val b3 = nextRow(a3)
    val b4 = nextRow(a4)
    val b5 = nextRow(a5)
    val b6 = nextRow(a6)
    val b7 = nextRow(a7)
    val sum0 = a0 xor b0
    val sum1 = a1 xor b1
    val sum2 = a2 xor b2
    val sum3 = a3 xor b3
    val sum4 = a4 xor b4
    val sum5 = a5 xor b5
    val sum6 = a6 xor b6
    val sum7 = a7 xor b7
    result(
        sum7 xor b0 xor rowAfterNext(sum0),
        sum0 xor sum7 xor b1 xor rowAfterNext(sum1),
        sum1 xor b2 xor rowAfterNext(sum2),
        sum2 xor sum7 xor b3 xor rowAfterNext(sum3),
        sum3 xor sum7 xor b4 xor rowAfterNext(sum4),
        sum4 xor b5 xor rowAfterNext(sum5),
        sum5 xor b6 xor rowAfterNext(sum6),
        sum6 xor b7 xor rowAfterNext(sum7),
    )
}

/** In the place of each row, the row below it. Row 0 is below row 3. */
private fun nextRow(word: Word): Word = (word ushr wordSize / 4) or (word shl wordSize - wordSize / 4)

/** In the place of each row, the second row below it. */
private fun rowAfterNext(word: Word): Word = (word ushr wordSize / 2) or (word shl wordSize / 2)

/**
 * SUBBYTES of FIPS 197: the S-box for each byte. The first argument holds bit 0 of all bytes, and
 * [result] gets the new words in the same order.
 *
 * The operations are the circuit with 113 gates by Joan Boyar, René Peralta and Cagdas Calik:
 * https://www.cs.yale.edu/homes/peralta/CircuitStuff/SLP_AES_113.txt. The names are theirs. They
 * number the bits of a byte from the highest one on, so u7 and s7 are bit 0.
 */
private inline fun substitute(
    u7: Word, u6: Word, u5: Word, u4: Word, u3: Word, u2: Word, u1: Word, u0: Word,
    result: (s7: Word, s6: Word, s5: Word, s4: Word, s3: Word, s2: Word, s1: Word, s0: Word) -> Unit,
) {
    val y14 = u3 xor u5
    val y13 = u0 xor u6
    val y9 = u0 xor u3
    val y8 = u0 xor u5
    val t0 = u1 xor u2
    val y1 = t0 xor u7
    val y4 = y1 xor u3
    val y12 = y13 xor y14
    val y2 = y1 xor u0
    val y5 = y1 xor u6
    val y3 = y5 xor y8
    val t1 = u4 xor y12
    val y15 = t1 xor u5
    val y20 = t1 xor u1
    val y6 = y15 xor u7
    val y10 = y15 xor t0
    val y11 = y20 xor y9
    val y7 = u7 xor y11
    val y17 = y10 xor y11
    val y19 = y10 xor y8
    val y16 = t0 xor y11
    val y21 = y13 xor y16
    val y18 = u0 xor y16

    val t2 = y12 and y15
    val t3 = y3 and y6
    val t4 = t3 xor t2
    val t5 = y4 and u7
    val t6 = t5 xor t2
    val t7 = y13 and y16
    val t8 = y5 and y1
    val t9 = t8 xor t7
    val t10 = y2 and y7
    val t11 = t10 xor t7
    val t12 = y9 and y11
    val t13 = y14 and y17
    val t14 = t13 xor t12
    val t15 = y8 and y10
    val t16 = t15 xor t12
    val t17 = t4 xor y20
    val t18 = t6 xor t16
    val t19 = t9 xor t14
    val t20 = t11 xor t16
    val t21 = t17 xor t14
    val t22 = t18 xor y19
    val t23 = t19 xor y21
    val t24 = t20 xor y18
    val t25 = t21 xor t22
    val t26 = t21 and t23
    val t27 = t24 xor t26
    val t28 = t25 and t27
    val t29 = t28 xor t22
    val t30 = t23 xor t24
    val t31 = t22 xor t26
    val t32 = t31 and t30
    val t33 = t32 xor t24
    val t34 = t23 xor t33
    val t35 = t27 xor t33
    val t36 = t24 and t35
    val t37 = t36 xor t34
    val t38 = t27 xor t36
    val t39 = t29 and t38
    val t40 = t25 xor t39
    val t41 = t40 xor t37
    val t42 = t29 xor t33
    val t43 = t29 xor t40
    val t44 = t33 xor t37
    val t45 = t42 xor t41

    val z0 = t44 and y15
    val z1 = t37 and y6
    val z2 = t33 and u7
    val z3 = t43 and y16
    val z4 = t40 and y1
    val z5 = t29 and y7
    val z6 = t42 and y11
    val z7 = t45 and y17
    val z8 = t41 and y10
    val z9 = t44 and y12
    val z10 = t37 and y3
    val z11 = t33 and y4
    val z12 = t43 and y13
    val z13 = t40 and y5
    val z14 = t29 and y2
    val z15 = t42 and y9
    val z16 = t45 and y14
    val z17 = t41 and y8

    val tc1 = z15 xor z16
    val tc2 = z10 xor tc1
    val tc3 = z9 xor tc2
    val tc4 = z0 xor z2
    val tc5 = z1 xor z0
    val tc6 = z3 xor z4
    val tc7 = z12 xor tc4
    val tc8 = z7 xor tc6
    val tc9 = z8 xor tc7
    val tc10 = tc8 xor tc9
    val tc11 = tc6 xor tc5
    val tc12 = z3 xor z5
    val tc13 = z13 xor tc1
    val tc14 = tc4 xor tc12
    val s3 = tc3 xor tc11
    val tc16 = z6 xor tc8
    val tc17 = z14 xor tc10
    val tc18 = tc13 xor tc14
    val s7 = (z12 xor tc18).inv()
    val tc20 = z15 xor tc16
    val tc21 = tc2 xor z11
    val s0 = tc3 xor tc16
    val s6 = (tc10 xor tc18).inv()
    val s4 = tc14 xor s3
    val s1 = (s3 xor tc16).inv()
    val tc26 = tc17 xor tc20
    val s2 = (tc26 xor z17).inv()
    val s5 = tc21 xor tc17

    result(s7, s6, s5, s4, s3, s2, s1, s0)
}
