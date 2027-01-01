package dev.eukleis.testkit

/**
 * The test cases of one published vector file, compiled into the tests by the build.
 *
 * A module declares the files it needs in the `testVectors` block of its build script. The build
 * then generates one property of this type for each file. [path] is the file's path under the
 * `vectors` folder of the repository.
 */
public class VectorFile private constructor(public val path: String, public val groups: List<VectorGroup>) {
    /** Every case of the file, in the order of the file. */
    public val cases: List<VectorCase> = groups.flatMap { it.cases }

    /**
     * Runs [test] on every case that [where] selects. It fails once at the end with the id and
     * the message of each case whose [test] threw, and the first of those exceptions as the cause.
     *
     * It also fails when [where] selects no case, so that a test cannot pass by running nothing.
     */
    @Suppress("TooGenericExceptionCaught")
    public fun forEachCase(where: (VectorCase) -> Boolean = { true }, test: (VectorCase) -> Unit) {
        val selected = cases.filter(where)
        if (selected.isEmpty()) throw AssertionError("$path: the test selected none of the ${cases.size} test cases")

        val failures = ArrayList<Pair<VectorCase, Throwable>>()
        for (case in selected) {
            try {
                test(case)
            } catch (failure: Throwable) {
                failures += case to failure
            }
        }
        if (failures.isEmpty()) return

        val report = buildString {
            append("$path: ${failures.size} of ${selected.size} test cases failed")
            for ((case, failure) in failures.take(LISTED_FAILURES)) {
                append("\n  ${case.id}: ${failure.message ?: failure::class.simpleName}")
            }
            if (failures.size > LISTED_FAILURES) append("\n  and ${failures.size - LISTED_FAILURES} more")
        }
        throw AssertionError(report, failures.first().second)
    }

    public companion object {
        /**
         * Rebuilds a file from the text that the `generateTestVectors` task wrote into [parts].
         * Generated code calls this, and tests do not need to.
         *
         * [caseCount] and [checksum] describe the cases as the build read them. A difference
         * means that this target compiled or decoded the text differently, and is an error.
         */
        public fun decode(path: String, caseCount: Int, checksum: UInt, parts: List<() -> String>): VectorFile {
            val text = buildString { for (part in parts) append(part()) }
            val file = VectorFile(path, decodeGroups(path, text))
            check(file.cases.size == caseCount && checksum(file.groups) == checksum) {
                "$path: the generated test vectors do not match what the build read from the file"
            }
            return file
        }
    }
}

/** Cases of a vector file that share parameters, such as a key size. */
public class VectorGroup internal constructor(public val params: Map<String, String>) {
    internal val mutableCases: MutableList<VectorCase> = ArrayList()

    public val cases: List<VectorCase> get() = mutableCases
}

/**
 * One test case of a vector file.
 *
 * [id] names the case within the file: `tcId 12` in a Wycheproof file, `line 40` in a NIST
 * response file, and a column value or a line number in a CSV file.
 */
public class VectorCase internal constructor(
    public val path: String,
    public val id: String,
    public val group: VectorGroup,
    public val fields: Map<String, String>,
) {
    /** The field [name] of this case, or else the parameter [name] of its group. */
    public operator fun get(name: String): String = getOrNull(name) ?: throw IllegalArgumentException("$this has no \"$name\"")

    /** As [get], but `null` when the case and its group have nothing named [name]. */
    public fun getOrNull(name: String): String? = fields[name] ?: group.params[name]

    /**
     * Whether the case or its group has something named [name]. A word that stands alone on a
     * line of a NIST response file, such as `FAIL`, is a name with an empty value.
     */
    public operator fun contains(name: String): Boolean = getOrNull(name) != null

    /** The value of [name], decoded from hex. */
    public fun bytes(name: String): ByteArray = hex(get(name))

    /** The value of [name], read as a decimal number. */
    public fun int(name: String): Int = get(name).toInt()

    /** The elements of a value that is a list in the vector file, such as `flags`. */
    public fun list(name: String): List<String> = get(name).split(',').filter { it.isNotEmpty() }

    override fun toString(): String = "$path, $id"
}

/** A failure report lists this many cases. A bug in the code under test can fail thousands. */
private const val LISTED_FAILURES = 10

// `encode` and `checksum` in build-logic write what the functions below read. Change both together.

private fun decodeGroups(path: String, text: String): List<VectorGroup> {
    val records = text.split(';')
    check(records.first() == "F,1") { "$path: the generated test vectors are in a format this testkit cannot read" }

    val groups = ArrayList<VectorGroup>()
    for (record in records.drop(1)) {
        val tokens = record.split(',')
        when (tokens.first()) {
            "G" -> groups += VectorGroup(decodePairs(tokens, from = 1))
            "C" -> {
                val group = groups.last()
                group.mutableCases += VectorCase(path, unescape(tokens[1]), group, decodePairs(tokens, from = 2))
            }
            else -> error("$path: the generated test vectors hold an unknown record")
        }
    }
    return groups
}

private fun decodePairs(tokens: List<String>, from: Int): Map<String, String> =
    buildMap {
        for (index in from until tokens.size) {
            val token = tokens[index]
            val equals = token.indexOf('=')
            put(unescape(token.substring(0, equals)), unescape(token.substring(equals + 1)))
        }
    }

/** Turns each `%` and two hex digits back into a byte, then reads the bytes as UTF-8. */
private fun unescape(token: String): String {
    if ('%' !in token) return token
    val bytes = ByteArray(token.length)
    var size = 0
    var index = 0
    while (index < token.length) {
        if (token[index] == '%') {
            bytes[size++] = token.substring(index + 1, index + 3).toInt(16).toByte()
            index += 3
        } else {
            bytes[size++] = token[index].code.toByte()
            index++
        }
    }
    return bytes.decodeToString(0, size)
}

/** The same 32-bit FNV-1a hash as `checksum` in build-logic. */
private fun checksum(groups: List<VectorGroup>): UInt {
    var hash = 0x811C9DC5u

    fun mixNumber(value: Int) {
        hash = (hash xor value.toUInt()) * 16777619u
    }

    fun mixText(text: String) {
        mixNumber(text.length)
        for (char in text) mixNumber(char.code)
    }

    fun mixPairs(pairs: Map<String, String>) {
        mixNumber(pairs.size)
        for ((name, value) in pairs) {
            mixText(name)
            mixText(value)
        }
    }

    mixNumber(groups.size)
    for (group in groups) {
        mixPairs(group.params)
        mixNumber(group.cases.size)
        for (case in group.cases) {
            mixText(case.id)
            mixPairs(case.fields)
        }
    }
    return hash
}
