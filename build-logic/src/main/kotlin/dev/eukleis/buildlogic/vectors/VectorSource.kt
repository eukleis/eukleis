package dev.eukleis.buildlogic.vectors

import org.gradle.api.GradleException

/**
 * The longest string constant in generated code, in characters.
 *
 * The JVM stores a string constant in at most 65,535 bytes. The data is ASCII, so a character is
 * one byte and this limit leaves a wide margin.
 */
internal const val MAX_STRING_LENGTH = 30_000

private val PATH = Regex("[A-Za-z0-9._/-]+")

/**
 * Writes a Kotlin file that declares [propertyName] in [packageName] as the `VectorFile` of
 * [vectors], the selected cases of the vector file at [path].
 *
 * The cases are stored as text, see [encode]. The text is cut into string constants of at most
 * [MAX_STRING_LENGTH] characters, and each constant is the body of its own function, because the
 * JVM also limits the size of a method.
 *
 * The file holds [path] in a string constant and in a comment, so the path is limited to
 * characters that mean nothing special in either. A bad [propertyName] or [packageName] needs no
 * check here: the generated file then fails to compile.
 */
internal fun vectorSource(packageName: String, propertyName: String, path: String, vectors: ParsedVectors): String {
    if (!PATH.matches(path)) {
        throw GradleException("$path: a vector file path may hold only letters, digits and the characters . _ - /")
    }
    val parts = encode(vectors).chunked(MAX_STRING_LENGTH)
    val caseCount = vectors.groups.sumOf { it.cases.size }
    return buildString {
        append("// Generated from the vector file $path by the generateTestVectors task. Do not edit.\n")
        append("\n")
        append("package $packageName\n")
        append("\n")
        append("import dev.eukleis.testkit.VectorFile\n")
        append("\n")
        append("/** The $caseCount test cases that this module uses from `$path`. */\n")
        append("internal val $propertyName: VectorFile by lazy {\n")
        append("    VectorFile.decode(\n")
        append("        path = \"$path\",\n")
        append("        caseCount = $caseCount,\n")
        append("        checksum = 0x${checksum(vectors).toString(16).uppercase().padStart(8, '0')}u,\n")
        append("        parts = listOf(\n")
        for (index in parts.indices) append("            ::${propertyName}Part$index,\n")
        append("        ),\n")
        append("    )\n")
        append("}\n")
        for ((index, part) in parts.withIndex()) {
            append("\n")
            append("private fun ${propertyName}Part$index(): String =\n")
            append("    \"$part\"\n")
        }
    }
}
