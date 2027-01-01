@file:OptIn(InternalEukleisApi::class)

package dev.eukleis.ciphers.aes

import dev.eukleis.ciphers.AeadAlgorithm
import dev.eukleis.ciphers.TAG_SIZE
import dev.eukleis.ciphers.isRightTag
import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.core.writeIntLE
import dev.eukleis.core.writeLongBE

/**
 * GCM with AES-256, by section 7 of NIST SP 800-38D, for tags of 16 bytes.
 *
 * An object keeps the round keys and the key of GHASH, and nothing of a message. So several
 * threads can use it at the same time.
 *
 * @param key 32 bytes. The object does not keep the array.
 * @param streamFrom makes the key stream that starts at a block. A test passes its own function, to
 * see that the object clears each stream.
 */
internal class AesGcm(
    key: ByteArray,
    private val streamFrom: (aes: Aes256, firstBlock: ByteArray) -> Aes256Ctr = ::Aes256Ctr,
) : AeadAlgorithm {
    private val aes = Aes256(key)
    private val hashKey = hashKey(aes)

    override fun encrypt(result: ByteArray, nonce: ByteArray, associatedData: ByteArray) {
        val size = result.size - TAG_SIZE
        val stream = streamOf(nonce)
        val mask = tagMask(stream)
        stream.xor(result, size)
        stream.clear()
        tag(mask, associatedData, result, size).copyInto(result, size)
    }

    override fun decrypt(text: ByteArray, tag: ByteArray, nonce: ByteArray, associatedData: ByteArray): Boolean {
        val stream = streamOf(nonce)
        val isValid = isRightTag(tag(tagMask(stream), associatedData, text, text.size), tag)
        if (isValid) stream.xor(text)
        stream.clear()
        return isValid
    }

    /** The key stream for [nonce]. */
    private fun streamOf(nonce: ByteArray): Aes256Ctr {
        val firstBlock = firstBlock(nonce)
        val stream = streamFrom(aes, firstBlock)
        // With the hash of a nonce, anyone who has the nonce can compute the key of GHASH.
        firstBlock.fill(0)
        return stream
    }

    /**
     * The block that the key stream for [nonce] starts at, which NIST SP 800-38D calls J0. A nonce
     * of 12 bytes stands in it as it is, before the number 1. For another size, the block is the
     * hash of the nonce and its size.
     */
    private fun firstBlock(nonce: ByteArray): ByteArray {
        if (nonce.size == 12) return nonce.copyOf(16).also { it[15] = 1 }
        val ghash = Ghash(hashKey)
        ghash.update(nonce)
        ghash.update(sizesBlock(0, nonce.size))
        return ghash.digest()
    }

    /** The first block of [stream]. It encrypts the hash, and the blocks after it encrypt the text. */
    private fun tagMask(stream: Aes256Ctr): ByteArray = ByteArray(TAG_SIZE).also { stream.xor(it) }

    /**
     * The tag of [associatedData], the encrypted bytes, which are the first [size] of [text], and
     * both sizes in bits. It takes the place of the [mask].
     */
    private fun tag(mask: ByteArray, associatedData: ByteArray, text: ByteArray, size: Int): ByteArray {
        val ghash = Ghash(hashKey)
        ghash.update(associatedData)
        ghash.update(text, size)
        ghash.update(sizesBlock(associatedData.size, size))
        val hash = ghash.digest()
        for (index in mask.indices) mask[index] = (mask[index].toInt() xor hash[index].toInt()).toByte()
        // With the hash of a message, anyone who has its ciphertext can compute the key of GHASH.
        hash.fill(0)
        return mask
    }
}

/** The last block that GHASH gets: both sizes in bits, each as a number of 8 bytes. */
internal fun sizesBlock(associatedDataSize: Int, textSize: Int): ByteArray {
    val block = ByteArray(16)
    block.writeLongBE(0, 8L * associatedDataSize)
    block.writeLongBE(8, 8L * textSize)
    return block
}

/** The key of GHASH: the encrypted block of zeros. */
private fun hashKey(aes: Aes256): GhashKey {
    val blocks = IntArray(4 * blocksPerState)
    val state = Words(8)
    aes.encrypt(blocks, state)
    val block = ByteArray(16)
    for (index in 0 until 4) block.writeIntLE(4 * index, blocks[index])
    val key = GhashKey(block)
    blocks.fill(0)
    state.clear()
    block.fill(0)
    return key
}
