@file:OptIn(InternalEukleisApi::class)

package dev.eukleis.ciphers.aes

import dev.eukleis.ciphers.AeadAlgorithm
import dev.eukleis.ciphers.TAG_SIZE
import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.core.equalBytes
import dev.eukleis.core.writeIntLE
import dev.eukleis.core.writeLongBE

/**
 * GCM with AES-256, by section 7 of NIST SP 800-38D, for nonces of 12 bytes and tags of 16 bytes.
 *
 * An object keeps the round keys and the key of GHASH, and nothing of a message. So several
 * threads can use it at the same time.
 *
 * @param key 32 bytes. The object does not keep the array.
 * @param streamOf makes the key stream for a nonce. A test passes its own function, to see that
 * the object clears each stream.
 */
internal class AesGcm(
    override val nonceSize: Int,
    key: ByteArray,
    private val streamOf: (aes: Aes256, nonce: ByteArray) -> Aes256Ctr = ::Aes256Ctr,
) : AeadAlgorithm {
    private val aes = Aes256(key)
    private val hashKey = hashKey(aes)

    override fun encrypt(plaintext: ByteArray, nonce: ByteArray, associatedData: ByteArray): ByteArray {
        // Before the key stream, because nothing clears the stream when there is no memory for this array.
        val result = plaintext.copyOf(plaintext.size + TAG_SIZE)
        val stream = streamOf(aes, nonce)
        val mask = tagMask(stream)
        stream.xor(result, plaintext.size)
        stream.clear()
        tag(mask, associatedData, result, plaintext.size).copyInto(result, plaintext.size)
        return result
    }

    override fun decrypt(ciphertext: ByteArray, nonce: ByteArray, associatedData: ByteArray): ByteArray? {
        val size = ciphertext.size - TAG_SIZE
        val text = ciphertext.copyOf(size)
        val tag = ciphertext.copyOfRange(size, ciphertext.size)

        val stream = streamOf(aes, nonce)
        val isValid = equalBytes(tag(tagMask(stream), associatedData, text, size), tag)
        // Only after the check, so that text never holds plaintext that nobody authenticated.
        if (isValid) stream.xor(text)
        stream.clear()
        return if (isValid) text else null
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
