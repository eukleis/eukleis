package dev.eukleis.core

import org.jetbrains.kotlin.cli.common.ExitCode
import org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import java.lang.reflect.Modifier
import java.nio.file.Files
import javax.tools.Diagnostic
import javax.tools.DiagnosticCollector
import javax.tools.JavaFileObject
import javax.tools.ToolProvider
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Compiles code of another module against the classes of `core`, as a user of the library would.
 * The Kotlin compiler checks opt-in requirements in the part that all targets share, so the JVM
 * stands for the others.
 */
class OptInTest {
    private class Compilation(val exitCode: ExitCode, val output: String) {
        /** The compiler's error lines without the path of the temporary file. */
        val errors: List<String> = output.lines().filter { ": error: " in it }.map { it.substringAfter("Snippet.kt:") }
    }

    private fun compile(source: String): Compilation {
        // Where the test found the classes of core and of the Kotlin standard library.
        val classpath = listOf(InternalEukleisApi::class.java, Unit::class.java)
            .map { File(it.protectionDomain.codeSource.location.toURI()).path }
        val directory = Files.createTempDirectory("eukleis-opt-in").toFile()
        try {
            val file = File(directory, "Snippet.kt")
            file.writeText(source)
            val output = ByteArrayOutputStream()
            val exitCode = K2JVMCompiler().exec(
                PrintStream(output, true),
                "-no-stdlib",
                "-no-reflect",
                "-classpath", classpath.joinToString(File.pathSeparator),
                "-d", File(directory, "classes").path,
                file.path,
            )
            return Compilation(exitCode, output.toString())
        } finally {
            directory.deleteRecursively()
        }
    }

    // One call for each declaration that core marks with @InternalEukleisApi.
    private val callsOfEveryHelper = """
        fun callEveryHelper(bytes: ByteArray) {
            println(bytes.readIntBE(0))
            println(bytes.readIntLE(0))
            bytes.writeIntBE(0, 1)
            bytes.writeIntLE(0, 1)
            println(bytes.readLongBE(0))
            println(bytes.readLongLE(0))
            bytes.writeLongBE(0, 1L)
            bytes.writeLongLE(0, 1L)
            println(maskOf(1))
        }
    """.trimIndent()

    @Test
    fun `a call of an internal helper without the opt-in does not compile`() {
        val compilation = compile("import dev.eukleis.core.*\n\n$callsOfEveryHelper\n")

        assertEquals(ExitCode.COMPILATION_ERROR, compilation.exitCode, compilation.output)
        // Line 4 of the snippet has the first call, and line 12 the ninth. The compiler prints the
        // message of the annotation with a lowercase first letter.
        assertEquals(
            listOf(
                "4:19: error: internal to Eukleis. It can change or disappear in any release.",
                "5:19: error: internal to Eukleis. It can change or disappear in any release.",
                "6:11: error: internal to Eukleis. It can change or disappear in any release.",
                "7:11: error: internal to Eukleis. It can change or disappear in any release.",
                "8:19: error: internal to Eukleis. It can change or disappear in any release.",
                "9:19: error: internal to Eukleis. It can change or disappear in any release.",
                "10:11: error: internal to Eukleis. It can change or disappear in any release.",
                "11:11: error: internal to Eukleis. It can change or disappear in any release.",
                "12:13: error: internal to Eukleis. It can change or disappear in any release.",
            ),
            compilation.errors,
            compilation.output,
        )
    }

    @Test
    fun `the same calls compile with the opt-in`() {
        val compilation = compile("import dev.eukleis.core.*\n\n@OptIn(InternalEukleisApi::class)\n$callsOfEveryHelper\n")

        assertEquals(ExitCode.OK, compilation.exitCode, compilation.output)
        assertEquals(emptyList(), compilation.errors, compilation.output)
    }

    @Test
    fun `the public functions compile without the opt-in`() {
        val compilation = compile(
            """
            import dev.eukleis.core.*

            fun callEveryPublicFunction(): Boolean {
                val bytes = hexToBytes(bytesToHex(randomBytes()))
                return equalBytes(bytes, randomBytes(16))
            }
            """.trimIndent(),
        )

        assertEquals(ExitCode.OK, compilation.exitCode, compilation.output)
        assertEquals(emptyList(), compilation.errors, compilation.output)
    }

    /** The errors of the Java compiler for [source], each as its line and the compiler's code for it. */
    private fun javaErrors(source: String): List<String> {
        val compiler = checkNotNull(ToolProvider.getSystemJavaCompiler()) { "this test needs a JDK, and the tests run on a JRE" }
        val classpath = File(InternalEukleisApi::class.java.protectionDomain.codeSource.location.toURI()).path
        val directory = Files.createTempDirectory("eukleis-java").toFile()
        try {
            val file = File(directory, "Snippet.java")
            file.writeText(source)
            val diagnostics = DiagnosticCollector<JavaFileObject>()
            compiler.getStandardFileManager(diagnostics, null, null).use { files ->
                val options = listOf("-classpath", classpath, "-d", File(directory, "classes").path, "-proc:none")
                compiler.getTask(null, files, diagnostics, options, null, files.getJavaFileObjects(file)).call()
            }
            return diagnostics.diagnostics.filter { it.kind == Diagnostic.Kind.ERROR }.map { "${it.lineNumber}: ${it.code}" }
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun `Java code can call the public functions and no internal helper`() {
        // Java has no opt-in, so the helpers are hidden from it. Line 7 has the first call of a
        // helper, and line 15 the ninth. Java finds the public functions on the class Bytes.
        val errors = javaErrors(
            """
            import dev.eukleis.core.Bytes;
            import dev.eukleis.core.EndianKt;
            import dev.eukleis.core.MaskKt;

            class Snippet {
                static void callEveryHelper(byte[] bytes) {
                    EndianKt.readIntBE(bytes, 0);
                    EndianKt.readIntLE(bytes, 0);
                    EndianKt.writeIntBE(bytes, 0, 1);
                    EndianKt.writeIntLE(bytes, 0, 1);
                    EndianKt.readLongBE(bytes, 0);
                    EndianKt.readLongLE(bytes, 0);
                    EndianKt.writeLongBE(bytes, 0, 1L);
                    EndianKt.writeLongLE(bytes, 0, 1L);
                    MaskKt.maskOf(1);
                }

                static boolean callEveryPublicFunction() {
                    byte[] bytes = Bytes.hexToBytes(Bytes.bytesToHex(Bytes.randomBytes()));
                    return Bytes.equalBytes(bytes, Bytes.randomBytes(16));
                }
            }
            """.trimIndent(),
        )

        // The code that the Java compiler gives a call of a method it cannot see.
        assertEquals((7..15).map { "$it: compiler.err.cant.resolve.location.args" }, errors)
    }

    @Test
    fun `the class files of core show Java the public functions with their exceptions and nothing else`() {
        // Kotlin compiles an internal top-level function to a public method, and Java ignores the
        // opt-in. A function of either kind shows up here unless it is hidden with @JvmSynthetic.
        //
        // A class file names the exceptions of a function only when the function carries @Throws.
        // Kotlin/Native reads the same annotation: without it, the exception ends a Swift program.
        val classFiles = File(InternalEukleisApi::class.java.protectionDomain.codeSource.location.toURI())
        val visible = classFiles.walkTopDown()
            .filter { it.extension == "class" }
            .map { Class.forName(it.relativeTo(classFiles).path.removeSuffix(".class").replace(File.separatorChar, '.')) }
            .filter { Modifier.isPublic(it.modifiers) && !it.isSynthetic }
            .flatMap { type ->
                type.declaredMethods
                    .filter { Modifier.isPublic(it.modifiers) && !it.isSynthetic }
                    .map { method ->
                        val parameters = method.parameterTypes.joinToString { it.simpleName }
                        val exceptions = method.exceptionTypes.map { it.simpleName }.sorted()
                        "${type.simpleName}.${method.name}($parameters)" +
                            if (exceptions.isEmpty()) "" else " throws ${exceptions.joinToString()}"
                    }
            }
            .sorted()
            .toList()

        assertEquals(
            listOf(
                "Bytes.bytesToHex(byte[])",
                "Bytes.equalBytes(byte[], byte[])",
                "Bytes.hexToBytes(String) throws IllegalArgumentException",
                "Bytes.randomBytes() throws IllegalArgumentException, IllegalStateException",
                "Bytes.randomBytes(int) throws IllegalArgumentException, IllegalStateException",
            ),
            visible,
        )
    }
}
