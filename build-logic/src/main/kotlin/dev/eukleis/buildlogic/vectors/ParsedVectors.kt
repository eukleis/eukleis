package dev.eukleis.buildlogic.vectors

/** The test cases of one vector file. Every source format is reduced to this form. */
internal data class ParsedVectors(val groups: List<ParsedGroup>)

/**
 * Cases that share parameters, such as a key size.
 *
 * [lists] names the parameters that are lists in the file. Their value is the elements joined by
 * commas.
 */
internal data class ParsedGroup(
    val params: Map<String, String>,
    val cases: List<ParsedCase>,
    val lists: Set<String> = emptySet(),
)

/**
 * One test case. [id] names it within its file, for example `tcId 12` or `line 40`.
 *
 * [lists] names the fields that are lists in the file. Their value is the elements joined by
 * commas.
 */
internal data class ParsedCase(val id: String, val fields: Map<String, String>, val lists: Set<String> = emptySet())
