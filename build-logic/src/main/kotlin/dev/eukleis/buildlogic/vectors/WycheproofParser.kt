package dev.eukleis.buildlogic.vectors

import groovy.json.JsonException
import groovy.json.JsonSlurperClassic

/**
 * Reads a JSON file in the layout of Project Wycheproof.
 *
 * Each entry of `testGroups` becomes a group, and its members other than `tests` become the
 * parameters. Each entry of `tests` becomes a case. Its `tcId` names it, and its other members
 * become the fields. A nested object adds its members under dotted names, such as `publicKey.wx`.
 * A list becomes its elements joined by commas, as for `flags`, and the case or the group records
 * that the value is a list. The `header` and `notes` of the file are left out.
 */
internal fun parseWycheproof(text: String): ParsedVectors {
    val file = parseJson(text) as? Map<*, *>

    val groups = file?.get("testGroups").asList("\"testGroups\"").map { entry ->
        val group = entry.asObject("a test group")
        val params = LinkedHashMap<String, String>()
        val paramLists = LinkedHashSet<String>()
        for ((name, value) in group) {
            if (name != "tests") flatten(name.toString(), value, params, paramLists)
        }
        val cases = group["tests"].asList("\"tests\"").map { test ->
            val members = test.asObject("a test")
            val fields = LinkedHashMap<String, String>()
            val fieldLists = LinkedHashSet<String>()
            for ((name, value) in members) {
                if (name != "tcId") flatten(name.toString(), value, fields, fieldLists)
            }
            ParsedCase("tcId ${scalar("tcId", members["tcId"])}", fields, fieldLists)
        }
        ParsedGroup(params, cases, paramLists)
    }

    val declared = file?.get("numberOfTests")
    val actual = groups.sumOf { it.cases.size }
    if (declared is Number && declared.toInt() != actual) {
        invalid("numberOfTests is $declared, but the file has $actual test cases")
    }
    return ParsedVectors(groups)
}

private fun Any?.asList(what: String): List<*> = this as? List<*> ?: invalid("$what is not a JSON list")

private fun Any?.asObject(what: String): Map<*, *> = this as? Map<*, *> ?: invalid("$what is not a JSON object")

// JsonListsParser.kt uses the two functions below too.

internal fun parseJson(text: String): Any? {
    if (text.isBlank()) invalid("not valid JSON: the file is empty")
    return try {
        // JsonSlurper reads an integer of more than 64 bits as another number. This parser keeps it.
        JsonSlurperClassic().parseText(text)
    } catch (e: JsonException) {
        invalid("not valid JSON: ${e.message}")
    }
}

internal fun flatten(name: String, value: Any?, into: MutableMap<String, String>, lists: MutableSet<String>) {
    when (value) {
        is Map<*, *> -> for ((member, nested) in value) flatten("$name.$member", nested, into, lists)
        is List<*> -> {
            val elements = value.map { scalar(name, it) }
            // The commas between the elements are the only mark of where one ends.
            elements.firstOrNull { it.isEmpty() || ',' in it }?.let {
                invalid("\"$name\" holds the list element \"$it\", which is empty or has a comma")
            }
            into[name] = elements.joinToString(",")
            lists += name
        }
        else -> into[name] = scalar(name, value)
    }
}

private fun scalar(name: String, value: Any?): String =
    when (value) {
        null -> invalid("\"$name\" is null")
        is String -> value
        is Number, is Boolean -> value.toString()
        else -> invalid("\"$name\" holds a list or an object inside a list")
    }
