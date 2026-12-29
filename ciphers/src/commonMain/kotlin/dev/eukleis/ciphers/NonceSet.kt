// Kotlin 2.5.0 still calls its atomic types for common code experimental.
@file:OptIn(ExperimentalAtomicApi::class)

package dev.eukleis.ciphers

import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi

/**
 * The nonces that one cipher object has used. Several threads can add nonces at the same time.
 *
 * Common Kotlin has no lock, so the set is a binary tree that only grows. Each node holds one
 * nonce. Below a node, the next bit of a nonce says on which side it goes on. A new nonce goes
 * to the first empty place on its way, in one atomic step.
 *
 * Two threads with the same nonce go the same way. Only one of them can fill the empty place, and
 * the other one then finds the nonce there.
 *
 * No way has more steps than a nonce has bits, whatever nonces come.
 */
internal class NonceSet {
    private class Node(val nonce: ByteArray) {
        val zero = AtomicReference<Node?>(null)
        val one = AtomicReference<Node?>(null)
    }

    private val root = AtomicReference<Node?>(null)

    /**
     * Adds [nonce], and returns whether it is new. All nonces of a set have the same size. The set
     * keeps the array, so nobody may change it afterwards.
     */
    fun add(nonce: ByteArray): Boolean {
        val new = Node(nonce)
        var place = root
        // The last byte first: a counter with its highest byte first changes there the most. The
        // way ends before the bits do, because all nonces below a node share the bits so far.
        var bit = 8 * nonce.size
        while (true) {
            val node = place.load()
            if (node == null) {
                if (place.compareAndSet(null, new)) return true
                // Another thread has just filled the place, so look at it again.
                continue
            }
            if (node.nonce.contentEquals(nonce)) return false
            bit--
            place = if ((nonce[bit / 8].toInt() shr (7 - bit % 8)) and 1 == 0) node.zero else node.one
        }
    }
}
