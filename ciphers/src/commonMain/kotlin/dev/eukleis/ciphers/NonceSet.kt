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
 * The nonces can have different sizes. Before its first byte, a nonce counts as having zeros. So a
 * way has at most one step for each bit of the longest nonce and one for each size, whatever nonces
 * come.
 */
internal class NonceSet {
    private class Node(val nonce: ByteArray) {
        val zero = AtomicReference<Node?>(null)
        val one = AtomicReference<Node?>(null)
    }

    private val root = AtomicReference<Node?>(null)

    /**
     * Adds [nonce], and returns whether it is new. The set keeps the array, so nobody may change it
     * afterwards.
     */
    fun add(nonce: ByteArray): Boolean {
        val new = Node(nonce)
        var place = root
        // The last byte first: a counter with its highest byte first changes there the most.
        var bit = 0
        while (true) {
            val node = place.load()
            if (node == null) {
                if (place.compareAndSet(null, new)) return true
                // Another thread has just filled the place, so look at it again.
                continue
            }
            if (node.nonce.contentEquals(nonce)) return false
            val byte = nonce.getOrElse(nonce.lastIndex - bit / 8) { 0 }
            place = if ((byte.toInt() shr (bit % 8)) and 1 == 0) node.zero else node.one
            bit++
        }
    }
}
