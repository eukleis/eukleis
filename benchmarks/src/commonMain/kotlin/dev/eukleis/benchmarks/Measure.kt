package dev.eukleis.benchmarks

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.DurationUnit
import kotlin.time.measureTime

/** The compiler cannot remove a computation whose result goes here. */
internal var sink: Int = 0

/**
 * Prints how long one of the operations of [run] takes: the fastest sample, and the median.
 *
 * Each call of [run] makes [operations] operations and returns a number that depends on all of
 * them. The first 400 ms are not counted: a JVM and a JavaScript engine compile the code in that
 * time. Then come [SAMPLES] samples of 2 to 4 ms each, or of one call when a call takes longer.
 *
 * Other work on the computer makes samples slower and never faster, and a short sample often runs
 * without a break. So the fastest sample changes the least from one run to the next. When the
 * median is far above it, the computer was busy.
 */
internal fun measure(name: String, operations: Int, run: () -> Int) {
    var calls = 1
    var warmUp = Duration.ZERO
    while (warmUp < 400.milliseconds) {
        val time = time(calls, run)
        warmUp += time
        if (time < 2.milliseconds) calls *= 2
    }

    val samples = List(SAMPLES) { time(calls, run).toDouble(DurationUnit.NANOSECONDS) / calls / operations }.sorted()
    println("${name.padEnd(28)} ${text(samples.first())} ns   median ${text(samples[SAMPLES / 2])} ns")
}

private const val SAMPLES = 100

private fun time(calls: Int, run: () -> Int): Duration = measureTime {
    repeat(calls) { sink = sink xor run() }
}

/** [value] with one digit after the point. */
private fun text(value: Double): String {
    val tenths = (value * 10 + 0.5).toLong()
    return "${tenths / 10}.${tenths % 10}".padStart(10)
}
