package dev.eukleis.buildlogic.vectors

/**
 * Reads a JSON file whose test cases are objects in lists, such as the file of tiny-secp256k1:
 *
 * ```
 * {"valid": [{"d": "01"}, {"d": "02"}], "invalid": {"sign": [{"d": "00"}]}}
 * ```
 *
 * Each list becomes a group. Its parameter `list` is the path of the list, such as
 * `invalid.sign`. Each object of the list becomes a case with an id such as `invalid.sign[0]`,
 * and the members of the object become the fields, as in a Wycheproof file.
 *
 * The groups can be in another order than the lists of the file, because the JSON parser does not
 * keep the order of an object's members. The cases of one list keep their order.
 */
internal fun parseJsonLists(text: String): ParsedVectors {
    val file = parseJson(text) as? Map<*, *> ?: invalid("the file is not a JSON object")
    return ParsedVectors(groupsOf(file, prefix = ""))
}

private fun groupsOf(members: Map<*, *>, prefix: String): List<ParsedGroup> =
    members.flatMap { (name, value) ->
        val path = "$prefix$name"
        when (value) {
            is Map<*, *> -> groupsOf(value, prefix = "$path.")
            is List<*> -> listOf(ParsedGroup(mapOf(LIST to path), value.mapIndexed { index, case -> caseOf("$path[$index]", case) }))
            else -> invalid("\"$path\" is not a JSON list or a JSON object")
        }
    }

private fun caseOf(id: String, value: Any?): ParsedCase {
    val members = value as? Map<*, *> ?: invalid("$id is not a JSON object")
    if (LIST in members) invalid("$id has a member \"$LIST\", which is the name of its list here")
    val fields = LinkedHashMap<String, String>()
    val lists = LinkedHashSet<String>()
    for ((name, member) in members) flatten(name.toString(), member, fields, lists)
    return ParsedCase(id, fields, lists)
}

/** The parameter of a group that holds the path of its list. */
private const val LIST = "list"
