package dev.eukleis.curves

import com.sun.management.HotSpotDiagnosticMXBean
import dev.eukleis.curves.weierstrass.DIGITS
import dev.eukleis.curves.weierstrass.LARGEST_DIGIT
import java.lang.management.ManagementFactory
import java.nio.ByteBuffer
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteIfExists
import kotlin.io.path.readBytes

/**
 * The arrays on the heap after a function has run, also those that no code can reach any more. They
 * show whether the function has overwritten its local arrays.
 *
 * This needs HotSpot, the usual JVM, which writes the heap to a file in the format HPROF.
 *
 * The heap also holds the arrays of the test. So a test computes the secret that it looks for after
 * the dump.
 */
internal class HeapDump private constructor(private val file: ByteBuffer) {
    fun byteArrays(size: Int): List<List<Byte>> = arrays(BYTE, size) { start -> List(size) { file.get(start + it) } }

    fun intArrays(size: Int): List<List<Int>> = arrays(INT, size) { start -> List(size) { file.getInt(start + 4 * it) } }

    /** The arrays of signed digits, which a multiplication makes from its scalar. */
    fun digits(): List<List<Int>> =
        // Other code in the JVM can leave arrays of the same size with other numbers.
        intArrays(DIGITS).filter { digits -> digits.all { it in 1 - LARGEST_DIGIT..LARGEST_DIGIT } }

    /**
     * The file has one record for each array: the byte 0x23, 12 bytes that identify the array, the
     * number of its elements in 4 bytes, the byte for their type, and the elements. A search for
     * this start is shorter than code that reads every kind of record. Other data could look the
     * same, and would then be one more array in the result.
     */
    private fun <T> arrays(type: Byte, size: Int, read: (start: Int) -> T): List<T> = buildList {
        for (at in 0 until file.limit() - HEADER) {
            if (file.get(at) == ARRAY && file.getInt(at + 13) == size && file.get(at + 17) == type) add(read(at + HEADER))
        }
    }

    companion object {
        private const val ARRAY: Byte = 0x23
        private const val BYTE: Byte = 8
        private const val INT: Byte = 10
        private const val HEADER = 18

        /** The heap after [function]. */
        fun after(function: () -> Unit): HeapDump {
            // Removes what earlier calls and tests left, and makes room, so that the JVM does not
            // collect the garbage of the function before the dump.
            System.gc()
            leaveControl()
            function()

            val folder = createTempDirectory("eukleis")
            val path = folder.resolve("heap.hprof")
            try {
                // false: also the objects that no code can reach
                ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean::class.java).dumpHeap(path.toString(), false)
                val dump = HeapDump(ByteBuffer.wrap(path.readBytes()))
                // Without the garbage, a test would find no secret and pass.
                check(dump.byteArrays(CONTROL_SIZE).any { array -> array.all { it == CONTROL } }) {
                    "the heap dump holds no garbage. With the collectors ZGC and Shenandoah, it never does"
                }
                return dump
            } finally {
                path.deleteIfExists()
                folder.deleteIfExists()
            }
        }

        private const val CONTROL_SIZE = 41
        private const val CONTROL: Byte = 101

        /** Makes an array that no code can reach afterwards. */
        private fun leaveControl() {
            ByteArray(CONTROL_SIZE).fill(CONTROL)
        }
    }
}
