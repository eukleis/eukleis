package dev.eukleis.buildlogic.vectors

import org.gradle.api.GradleException

/** The file formats the converter reads. */
enum class VectorFormat {
    /** A JSON file in the layout of Project Wycheproof. */
    WYCHEPROOF,

    /** A JSON file whose test cases are objects in lists. */
    JSON_LISTS,

    /** A NIST CAVP response file. */
    RSP,

    /** Comma-separated values under a header row. */
    CSV,
}

/**
 * What a module asks of one vector file. [path] is relative to the `vectors` folder.
 *
 * [where] maps a name to the values wanted for it. A case is kept when, for every name, its field
 * of that name has one of the values, or else the parameter of that name in its group has. A
 * field or parameter that is a list has a value when one of its elements is that value.
 *
 * [idColumn] applies to CSV files: the column whose value names each case. Without it, the line
 * number names the case.
 */
internal class VectorRequest(
    val path: String,
    val format: VectorFormat,
    val where: Map<String, List<String>> = emptyMap(),
    val idColumn: String? = null,
)

/** A vector file that breaks the rules of its format. The message does not name the file. */
internal class InvalidVectorsException(message: String) : RuntimeException(message)

internal fun invalid(message: String): Nothing = throw InvalidVectorsException(message)

/**
 * What [case] has under [name]: its own field, or else the parameter of [group]. A list gives its
 * elements, any other value gives itself, and a missing name gives nothing.
 */
private fun valuesOf(group: ParsedGroup, case: ParsedCase, name: String): List<String> {
    val inCase = name in case.fields
    val value = (if (inCase) case.fields[name] else group.params[name]) ?: return emptyList()
    val isList = if (inCase) name in case.lists else name in group.lists
    return if (isList) value.split(',').filter { it.isNotEmpty() } else listOf(value)
}

/**
 * Reads the test cases that [request] asks for from [text], the content of the vector file.
 *
 * Throws a [GradleException] that names the file when the file is malformed, has no test case,
 * has none that meets the conditions, or has none with one of the wanted values. Tests that
 * silently run fewer cases than the build script asks for would pass.
 */
internal fun readVectors(request: VectorRequest, text: String): ParsedVectors {
    val all = try {
        when (request.format) {
            VectorFormat.WYCHEPROOF -> parseWycheproof(text)
            VectorFormat.JSON_LISTS -> parseJsonLists(text)
            VectorFormat.RSP -> parseRsp(text)
            VectorFormat.CSV -> parseCsv(text, request.idColumn)
        }
    } catch (e: InvalidVectorsException) {
        throw GradleException("${request.path}: ${e.message}", e)
    }
    val ids = all.groups.flatMap { group -> group.cases.map { it.id } }
    if (ids.isEmpty()) throw GradleException("${request.path}: the file has no test case")
    // A failing test names its case by this ID, so two cases must not share one.
    ids.groupingBy { it }.eachCount().entries.firstOrNull { it.value > 1 }?.let {
        throw GradleException("${request.path}: two test cases have the id \"${it.key}\"")
    }
    val total = ids.size

    // A wanted value that no case has is a mistake in the build script, such as a typing error.
    // Without this check the other values of its condition would hide it.
    for ((name, values) in request.where) {
        val present = all.groups.flatMapTo(HashSet()) { group -> group.cases.flatMap { valuesOf(group, it, name) } }
        values.firstOrNull { it !in present }?.let {
            throw GradleException("${request.path}: no test case has $name = $it")
        }
    }

    val wanted = all.groups.mapNotNull { group ->
        val cases = group.cases.filter { case ->
            request.where.all { (name, values) -> valuesOf(group, case, name).any { it in values } }
        }
        if (cases.isEmpty()) null else group.copy(cases = cases)
    }
    if (wanted.isEmpty()) {
        val conditions = request.where.entries.joinToString(" and ") { (name, values) -> "$name = ${values.joinToString(" or ")}" }
        throw GradleException("${request.path}: none of the $total test cases has $conditions")
    }
    return ParsedVectors(wanted)
}
