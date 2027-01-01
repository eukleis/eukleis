package dev.eukleis.buildlogic.vectors

/**
 * Reads a NIST CAVP response file.
 *
 * A case is a run of `name = value` lines, and a blank line ends it. A line without `=`, such as
 * `FAIL`, becomes a field with an empty value. A line without `=` that holds only hex digits is
 * an error: it is what a value wrapped onto a second line leaves behind.
 *
 * A line of the form `[name = value]` is a parameter of the cases below it. Such a line starts a
 * new group when it follows a case, and the new group has only the parameters given from there
 * on. A bracket line with more than one `=` is an error. The ID of a case is the number of its
 * first line.
 */
@Suppress("CyclomaticComplexMethod")
internal fun parseRsp(text: String): ParsedVectors {
    val groups = ArrayList<ParsedGroup>()
    var params = LinkedHashMap<String, String>()
    var cases = ArrayList<ParsedCase>()
    var fields: LinkedHashMap<String, String>? = null
    var firstLine = 0

    fun endCase() {
        fields?.let { cases += ParsedCase("line $firstLine", it) }
        fields = null
    }

    fun endGroup() {
        endCase()
        if (cases.isNotEmpty()) groups += ParsedGroup(params, cases)
        params = LinkedHashMap()
        cases = ArrayList()
    }

    text.lineSequence().forEachIndexed { index, raw ->
        val line = raw.trim()
        when {
            line.isEmpty() -> endCase()
            line.startsWith("#") -> Unit
            line.startsWith("[") -> {
                if (fields != null || cases.isNotEmpty()) endGroup()
                val parameter = line.removePrefix("[").removeSuffix("]")
                // Some CAVP files write `[Alen = 0, Plen = 0]`. No pinned file does.
                if (parameter.count { it == '=' } > 1) invalid("line ${index + 1} holds several parameters in one pair of brackets")
                val (name, value) = nameAndValue(parameter)
                params[name] = value
            }
            else -> {
                val current = fields ?: LinkedHashMap<String, String>().also {
                    fields = it
                    firstLine = index + 1
                }
                if (line.all { it in HEX_DIGITS }) {
                    invalid(
                        "line ${index + 1} holds only hex digits, like the rest of a value that was wrapped. " +
                            "Write each value on one line",
                    )
                }
                val (name, value) = nameAndValue(line)
                if (current.put(name, value) != null) invalid("line ${index + 1} repeats the field \"$name\"")
            }
        }
    }
    endGroup()
    return ParsedVectors(groups)
}

private const val HEX_DIGITS = "0123456789abcdefABCDEF"

private fun nameAndValue(line: String): Pair<String, String> {
    val equals = line.indexOf('=')
    return if (equals < 0) line to "" else line.substring(0, equals).trim() to line.substring(equals + 1).trim()
}
