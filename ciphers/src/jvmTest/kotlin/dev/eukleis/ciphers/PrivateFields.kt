package dev.eukleis.ciphers

import java.lang.reflect.Modifier

/**
 * For each array that [instance] holds, the name of its field and how many elements are not 0. The
 * tests of clearing read private fields, because no function shows what an object still holds.
 */
internal fun nonZeroElements(instance: Any): Map<String, Int> =
    instance.javaClass.declaredFields
        .filter { it.type.isArray && !Modifier.isStatic(it.modifiers) }
        .associate { field ->
            field.isAccessible = true
            field.name to when (val array = field.get(instance)) {
                is IntArray -> array.count { it != 0 }
                is LongArray -> array.count { it != 0L }
                is DoubleArray -> array.count { it != 0.0 }
                else -> error("${field.name} is an array of another type")
            }
        }
