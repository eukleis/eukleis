package dev.eukleis.buildlogic.vectors

/**
 * Reads comma-separated values.
 *
 * The first row names the columns. Each later row is a case with one field per column, and all
 * cases form one group without parameters. A field in double quotes can hold commas, line breaks
 * and quotes written twice. A quote anywhere else is an error. Blank lines are skipped.
 *
 * The ID of a case is its value in [idColumn], or without one the number of its first line.
 */
internal fun parseCsv(text: String, idColumn: String?): ParsedVectors {
    val rows = readRows(text)
    if (rows.isEmpty()) return ParsedVectors(emptyList())

    val header = rows.first().fields
    header.groupingBy { it }.eachCount().entries.firstOrNull { it.value > 1 }?.let {
        invalid("the header has two columns named \"${it.key}\"")
    }
    if (idColumn != null && idColumn !in header) invalid("the header has no column \"$idColumn\"")

    val cases = rows.drop(1).map { row ->
        if (row.fields.size != header.size) {
            invalid("line ${row.line} has ${row.fields.size} fields, but the header has ${header.size}")
        }
        val fields = header.zip(row.fields).toMap(LinkedHashMap())
        ParsedCase(if (idColumn == null) "line ${row.line}" else "$idColumn ${fields.getValue(idColumn)}", fields)
    }
    return ParsedVectors(if (cases.isEmpty()) emptyList() else listOf(ParsedGroup(emptyMap(), cases)))
}

private class Row(val line: Int, val fields: List<String>)

@Suppress("CyclomaticComplexMethod")
private fun readRows(text: String): List<Row> {
    val rows = ArrayList<Row>()
    var fields = ArrayList<String>()
    val field = StringBuilder()
    var inQuotes = false
    var quoteLine = 0
    // A quoted field can be empty, so the row "" is one empty field and not a blank line.
    var fieldWasQuoted = false
    var line = 1
    var rowLine = 1

    fun endField() {
        fields += field.toString()
        field.setLength(0)
        fieldWasQuoted = false
    }

    fun endRow() {
        val blank = fields.isEmpty() && field.isEmpty() && !fieldWasQuoted
        if (!blank) {
            endField()
            rows += Row(rowLine, fields)
            fields = ArrayList()
        }
    }

    var index = 0
    while (index < text.length) {
        val char = text[index]
        if (inQuotes) {
            when {
                char == '"' && text.getOrNull(index + 1) == '"' -> {
                    field.append('"')
                    index++
                }
                char == '"' -> inQuotes = false
                else -> {
                    if (char == '\n') line++
                    field.append(char)
                }
            }
        } else {
            when (char) {
                '"' -> {
                    if (field.isNotEmpty()) invalid("line $line has a quote in a field that does not start with a quote")
                    inQuotes = true
                    quoteLine = line
                    fieldWasQuoted = true
                }
                ',' -> endField()
                // The carriage return of a CRLF line break. The line feed ends the row.
                '\r' -> if (text.getOrNull(index + 1) != '\n') invalid("line $line has a carriage return that no line feed follows")
                '\n' -> {
                    endRow()
                    line++
                    rowLine = line
                }
                else -> {
                    if (fieldWasQuoted) invalid("line $line has text after the closing quote of a field")
                    field.append(char)
                }
            }
        }
        index++
    }
    if (inQuotes) invalid("line $quoteLine opens a quote that never closes")
    endRow()
    return rows
}
