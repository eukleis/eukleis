package dev.eukleis.curves.weierstrass

import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.util.spi.ToolProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Reads from the class files which functions call which, and checks that no function that gets a
 * secret key reaches one whose name contains `VariableTime`.
 *
 * It finds more calls than there are: a call counts as a call of every function with the same name
 * and the same parameters, and each function of a class counts as a caller of every lambda,
 * function reference and anonymous object in that class.
 *
 * It misses a call through reflection, and one that another library makes on an object of a class
 * with a name, such as a `Comparator` that a sort calls.
 */
class VariableTimeMultiplicationTest {
    private val callsOf: Map<Function, Set<Function>> = readCalls()

    @Test
    fun noFunctionWithASecretKeyReachesTheVariableTimeMultiplication() {
        val variableTime = callsOf.keys.filter { "VariableTime" in it.name }
        assertEquals(
            setOf("edwards/VariableTimeMultiplicationKt", "modular/DigitsKt", "weierstrass/VariableTimeMultiplicationKt"),
            variableTime.map { it.type.substringAfter("/curves/") }.toSet(),
        )

        val withSecretKey = callsOf.keys.filter { getsSecretKey(it) }
        val reached = reachedFrom(withSecretKey)

        // Without these lines, the test would also pass when it finds no calls at all.
        for (name in listOf("WeierstrassPrivateKey", "EdwardsPrivateKey")) {
            assertTrue(withSecretKey.any { it.type.endsWith("/$name") }, "the functions of $name")
        }
        for (name in listOf("secp256k1", "curve25519")) {
            assertTrue(reached.keys.any { it.type.endsWith("/$name/FieldElement") && it.name == "multiply" }, "the products of $name")
        }

        for (function in variableTime) {
            assertTrue(function !in reached, "a secret key reaches it: ${pathTo(function, reached)}")
        }
    }

    /** A function of a private key, one with a private key as a parameter, or a multiplication for secret scalars. */
    private fun getsSecretKey(function: Function): Boolean =
        "PrivateKey" in function.type ||
            "PrivateKey;" in function.descriptor.substringBefore(')') ||
            function.type.endsWith("/ConstantTimeMultiplicationKt")

    /** Each function that [start] reaches, with the function that calls it, or null for those in [start]. */
    private fun reachedFrom(start: List<Function>): Map<Function, Function?> {
        val callers = LinkedHashMap<Function, Function?>()
        start.associateWithTo(callers) { null }
        val open = ArrayDeque(start)
        while (open.isNotEmpty()) {
            val caller = open.removeFirst()
            for (called in callsOf.getValue(caller)) {
                if (called !in callers) {
                    callers[called] = caller
                    open += called
                }
            }
        }
        return callers
    }

    private fun pathTo(function: Function, callers: Map<Function, Function?>): String =
        generateSequence(function) { callers[it] }.toList().reversed().joinToString(" -> ") { "${it.type.substringAfterLast('/')}.${it.name}" }

    /** The calls of each function of the module, among the functions of the module. */
    private fun readCalls(): Map<Function, Set<Function>> {
        val named = LinkedHashMap<Function, MutableSet<Function>>()
        var type = ""
        var name = ""
        var function: Function? = null
        for (line in disassemble()) {
            val call = CALL.find(line)
            when {
                line.startsWith("Compiled from") -> Unit
                // The first line of a class: "public final class dev.eukleis.curves.P256 {"
                !line.startsWith(" ") && line.endsWith("{") ->
                    type = checkNotNull(TYPE.find(line)) { line }.groupValues[1].replace('.', '/')
                // The first line of a function: "  public final void clear();"
                line.startsWith("  ") && line[2] != ' ' && '(' in line -> {
                    name = line.substringBefore('(').substringAfterLast(' ')
                    // A constructor has the name of its class there.
                    if (name.replace('.', '/') == type) name = "<init>"
                }
                line == "  static {};" -> name = "<clinit>"
                line.startsWith("    descriptor: (") -> {
                    function = Function(type, name, line.substringAfter("descriptor: "))
                    check(named.put(function, LinkedHashSet()) == null) { "$function is there twice, so a name was not read" }
                }
                call != null -> {
                    val (calledType, calledName, descriptor) = call.destructured
                    named.getValue(checkNotNull(function)) +=
                        Function(calledType.ifEmpty { type }, calledName.trim('"'), descriptor)
                }
            }
        }

        val byName = named.keys.groupBy { it.name to it.descriptor }
        // Kotlin compiles a lambda to a function of the same class, and a function reference or an
        // anonymous object to a class with a number at the end, such as P256$sign$1.
        val lambdas = named.keys.filter { "\$lambda\$" in it.name }.groupBy { it.type }
        val anonymous = named.keys.filter { it.type.substringAfterLast('$').toIntOrNull() != null }
        return named.mapValues { (caller, calls) ->
            val called = calls.flatMap { call ->
                // A class can override the function that the call names, but not a constructor.
                if (call.name == "<init>") listOf(call).filter { it in named } else byName[call.name to call.descriptor].orEmpty()
            }
            (called + lambdas[caller.type].orEmpty() + anonymous.filter { it.type.startsWith(caller.type + "$") }).toSet()
        }
    }

    /** The output of `javap`, which is part of every JDK, for all class files of the module. */
    private fun disassemble(): List<String> {
        val classFiles = File(WeierstrassCurve::class.java.protectionDomain.codeSource.location.toURI())
            .walkTopDown().filter { it.extension == "class" }.map { it.path }.toList()
        val output = StringWriter()
        val javap = ToolProvider.findFirst("javap").orElseThrow { AssertionError("the tests need a JDK with javap") }
        val exitCode = javap.run(PrintWriter(output), PrintWriter(output), "-c", "-p", "-s", *classFiles.toTypedArray())
        check(exitCode == 0) { "javap failed: ${output.toString().take(500)}" }
        return output.toString().lines()
    }

    /** @param type the name of the class, with slashes */
    private data class Function(val type: String, val name: String, val descriptor: String)

    private companion object {
        val TYPE = Regex("""(?:class|interface) ([\w.$]+)""")

        // "12: invokevirtual #34 // Method dev/eukleis/curves/P256.name:(I)V", without a class
        // for a function of the same class.
        val CALL = Regex("""\binvoke\w+ .*// (?:Interface)?Method (?:([\w/$]+)\.)?([^.:]+):(\(.*)$""")
    }
}
