package dev.eukleis.testkit

import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/** Calls [test] with an array to which another thread writes the [values] again and again. */
public fun whileAnotherThreadWrites(values: List<ByteArray>, test: (shared: ByteArray) -> Unit) {
    val shared = values[0].copyOf()
    val isDone = AtomicBoolean(false)
    val writer = thread(isDaemon = true) {
        while (!isDone.get()) for (value in values) value.copyInto(shared)
    }
    try {
        test(shared)
    } finally {
        isDone.set(true)
        writer.join()
    }
}
