package dev.eukleis.benchmarks

import kotlin.math.abs
import kotlin.math.roundToLong
import kotlin.math.sqrt
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlin.time.measureTime

/** A z beyond this limit counts as a difference. Without one, chance gives such a z in 1 of about 150,000 runs. */
private const val LIMIT = 4.5

/** A JVM compiles the code in this time. The samples of this time are not counted. */
private val WARM_UP = 3.seconds

/** The number of pairs whose inputs are made at once, before the first of them is used. */
private const val BATCH = 200

/** The compiler cannot remove a computation whose result goes here. */
private var lastResult: Any? = null

/**
 * Measures [run] with inputs from [first] and from [second], and prints whether its time tells the
 * two kinds of input apart. Returns true when it does.
 *
 * Each sample is a pair: one call with each kind, right after each other and in random order. So
 * both calls run under the same conditions, such as the clock rate of the processor. Only the
 * difference of the two times counts.
 *
 * The test is the signed-rank test of Wilcoxon. It sorts the differences by size and adds up their
 * ranks, those of one sign against those of the other. z is this sum in units of its standard
 * deviation. A few samples that other work on the computer made very slow change it only a little.
 *
 * The line also has the average difference, without the tenth of the pairs that differ the most.
 * The number after ± is [LIMIT] times its standard error: about the smallest difference that the
 * test would notice. It gets smaller with more [time]. So "same" means only that no larger
 * difference was found.
 *
 * @param run returns the result of the function under test as an object. A number would not do: on
 * the JVM it becomes an `Integer` from a table, and reading the table takes longer for a number
 * that was not used lately. That looks like a function whose time depends on its secret.
 */
internal fun compareTimes(
    name: String,
    time: Duration,
    first: () -> ByteArray,
    second: () -> ByteArray,
    run: (ByteArray) -> Any,
): Boolean {
    val differences = Differences()
    val start = TimeSource.Monotonic.markNow()
    while (start.elapsedNow() < WARM_UP + time) {
        val isWarm = start.elapsedNow() > WARM_UP
        val isSwapped = BooleanArray(BATCH) { Random.nextBoolean() }
        // Makes the inputs first and copies them in the order of their use. So the two kinds do not
        // differ in where they are in memory.
        val inputs = isSwapped.map { swapped ->
            val pair = listOf(first(), second())
            (if (swapped) pair.reversed() else pair).map { it.copyOf() }
        }
        for ((index, pair) in inputs.withIndex()) {
            val (one, other) = pair
            val timeOfOne = measureTime { lastResult = run(one) }
            val timeOfOther = measureTime { lastResult = run(other) }
            val difference = (timeOfOther - timeOfOne).inWholeNanoseconds
            if (isWarm) differences.add(if (isSwapped[index]) -difference else difference)
        }
    }

    val sorted = differences.sortedBySize()
    val z = signedRank(sorted)
    val isDifferent = abs(z) > LIMIT
    println(
        name.padEnd(40) + (if (isDifferent) "DIFFERENT" else "same").padEnd(11) +
            "z ${text(z)}   difference ${averageOfMost(sorted)} ns   ${sorted.size} pairs",
    )
    return isDifferent
}

/** Differences in nanoseconds. A list would make an object for each, and the garbage collector would disturb the measurement. */
private class Differences {
    private var values = LongArray(1 shl 16)
    private var size = 0

    fun add(value: Long) {
        if (size == values.size) values = values.copyOf(2 * size)
        values[size++] = value
    }

    /** All differences, the smallest first, whatever their sign. */
    fun sortedBySize(): LongArray {
        // The lowest bit holds the sign, so that the usual order of numbers is the one by size.
        val coded = LongArray(size) { 2 * abs(values[it]) + if (values[it] < 0) 1 else 0 }
        coded.sort()
        return LongArray(size) { if (coded[it] and 1 == 1L) -(coded[it] / 2) else coded[it] / 2 }
    }
}

/** z of the signed-rank test for the differences in [sorted], which are in the order of their size. */
private fun signedRank(sorted: LongArray): Double {
    var sum = 0.0
    var variance = 0.0
    var start = 0
    while (start < sorted.size) {
        var end = start
        while (end < sorted.size && abs(sorted[end]) == abs(sorted[start])) end++
        // Differences of one size share the average of their ranks. A difference of 0 has no sign.
        val rank = (start + 1 + end) / 2.0
        if (sorted[start] != 0L) {
            for (index in start until end) sum += if (sorted[index] > 0) rank else -rank
            variance += rank * rank * (end - start)
        }
        start = end
    }
    return if (variance == 0.0) 0.0 else sum / sqrt(variance)
}

/** The average of the smaller 90 percent of [sorted], and [LIMIT] times its standard error. */
private fun averageOfMost(sorted: LongArray): String {
    var count = sorted.size * 9 / 10
    // Differences of one size are sorted by their sign. So only all of them together are fair.
    while (count < sorted.size && abs(sorted[count]) == abs(sorted[count - 1])) count++
    var sum = 0.0
    for (index in 0 until count) sum += sorted[index]
    val average = sum / count
    var squares = 0.0
    for (index in 0 until count) squares += (sorted[index] - average) * (sorted[index] - average)
    return "${text(average)} ± ${text(LIMIT * sqrt(squares / count / count))}"
}

/** [value] with one digit after the point. */
private fun text(value: Double): String {
    val tenths = (abs(value) * 10).roundToLong()
    return "${if (value < 0 && tenths > 0) "-" else ""}${tenths / 10}.${tenths % 10}".padStart(8)
}
