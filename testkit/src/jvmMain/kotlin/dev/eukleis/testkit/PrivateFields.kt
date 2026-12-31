package dev.eukleis.testkit

import java.lang.reflect.Modifier

// The tests of clearing read private fields, because no public function shows what an object still
// holds. They change with the fields.

/** The value of the private field [name] of [instance], which its class or a class above that one declares. */
public fun privateField(instance: Any, name: String): Any =
    generateSequence<Class<*>>(instance.javaClass) { it.superclass }
        .firstNotNullOf { type -> type.declaredFields.find { it.name == name } }
        .apply { isAccessible = true }
        .get(instance)

/** For each array that [instance] holds, the name of its field and how many elements are not 0. */
public fun nonZeroElements(instance: Any): Map<String, Int> =
    instance.javaClass.declaredFields
        .filter { it.type.isArray && !Modifier.isStatic(it.modifiers) }
        .associate { field ->
            field.name to when (val array = privateField(instance, field.name)) {
                is ByteArray -> array.count { it != 0.toByte() }
                is IntArray -> array.count { it != 0 }
                is LongArray -> array.count { it != 0L }
                is DoubleArray -> array.count { it != 0.0 }
                else -> error("${field.name} is an array of another type")
            }
        }
