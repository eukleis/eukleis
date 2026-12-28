package dev.eukleis.buildlogic.vectors

// `VectorFile.decode` in the testkit module reads what this file writes. Change both together.

/**
 * Writes [vectors] as one line of text that needs no escaping inside a Kotlin string constant.
 *
 * The text is a list of records separated by `;`. A record is a list of tokens separated by `,`.
 * The first record is `F,1`, the version of this format. A record that starts with `G` opens a
 * group, and its other tokens are the parameters as `name=value`. A record that starts with `C`
 * is a case of the group opened last: the ID, then the fields as `name=value`.
 *
 * Names, values and IDs keep ASCII letters, digits, spaces and the characters `_-.:/()+`. Every
 * other byte of their UTF-8 form is written as `%` and two hex digits.
 */
internal fun encode(vectors: ParsedVectors): String =
    buildString {
        append("F,1")
        for (group in vectors.groups) {
            append(";G")
            appendPairs(group.params)
            for (case in group.cases) {
                append(";C,")
                appendEscaped(case.id)
                appendPairs(case.fields)
            }
        }
    }

private fun StringBuilder.appendPairs(pairs: Map<String, String>) {
    for ((name, value) in pairs) {
        append(',')
        appendEscaped(name)
        append('=')
        appendEscaped(value)
    }
}

private const val PLAIN_PUNCTUATION = " _-.:/()+"
private const val HEX_DIGITS = "0123456789ABCDEF"

private fun StringBuilder.appendEscaped(text: String) {
    for (byte in text.toByteArray(Charsets.UTF_8)) {
        val code = byte.toInt() and 0xFF
        val char = code.toChar()
        if (char in 'a'..'z' || char in 'A'..'Z' || char in '0'..'9' || char in PLAIN_PUNCTUATION) {
            append(char)
        } else {
            append('%').append(HEX_DIGITS[code shr 4]).append(HEX_DIGITS[code and 0xF])
        }
    }
}

/**
 * A 32-bit FNV-1a hash over the parameters, IDs and fields of [vectors], in order.
 *
 * The generated code carries this value, and the decoder computes it again from what it decoded.
 * The two differ when a target compiles or decodes the data differently from the JVM that ran the
 * build.
 */
internal fun checksum(vectors: ParsedVectors): UInt {
    var hash = 0x811C9DC5u // The FNV offset basis.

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

    mixNumber(vectors.groups.size)
    for (group in vectors.groups) {
        mixPairs(group.params)
        mixNumber(group.cases.size)
        for (case in group.cases) {
            mixText(case.id)
            mixPairs(case.fields)
        }
    }
    return hash
}
