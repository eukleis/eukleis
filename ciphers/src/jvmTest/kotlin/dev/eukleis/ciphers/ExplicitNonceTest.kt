package dev.eukleis.ciphers

import org.jetbrains.kotlin.cli.common.ExitCode
import org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Compiles code of another module against the classes of `ciphers`, as a user of the library
 * would. The Kotlin compiler checks opt-in requirements in the part that all targets share, so
 * the JVM stands for the others.
 *
 * These tests are not dummies: the opt-in is in force while the functions are still stubs.
 */
class ExplicitNonceTest {
    private class Compilation(val exitCode: ExitCode, val output: String) {
        /** The compiler's error lines without the path of the temporary file. */
        val errors: List<String> = output.lines().filter { ": error: " in it }.map { it.substringAfter("Snippet.kt:") }
    }

    private fun compile(source: String): Compilation {
        // Where the test found the classes of ciphers and of the Kotlin standard library.
        val classpath = listOf(Aead::class.java, Unit::class.java)
            .map { File(it.protectionDomain.codeSource.location.toURI()).path }
        val directory = Files.createTempDirectory("eukleis-explicit-nonce").toFile()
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

    private val callOfEncryptWithNonce = """
        fun encryptUnderACounter(cipher: Aead, counter: ByteArray, plaintext: ByteArray): ByteArray =
            cipher.encryptWithNonce(counter, plaintext)
    """.trimIndent()

    @Test
    fun `a call of encryptWithNonce without the opt-in does not compile`() {
        val compilation = compile("import dev.eukleis.ciphers.*\n\n$callOfEncryptWithNonce\n")

        assertEquals(ExitCode.COMPILATION_ERROR, compilation.exitCode, compilation.output)
        // Line 4 of the snippet has the call. The compiler prints the message of the annotation
        // with a lowercase first letter.
        assertEquals(
            listOf(
                "4:12: error: a nonce that repeats under one key breaks the cipher. " +
                    "encrypt takes a new random nonce for each message.",
            ),
            compilation.errors,
            compilation.output,
        )
    }

    @Test
    fun `the same call compiles with the opt-in`() {
        val compilation = compile(
            "import dev.eukleis.ciphers.*\n\n@OptIn(ExplicitNonce::class)\n$callOfEncryptWithNonce\n",
        )

        assertEquals(ExitCode.OK, compilation.exitCode, compilation.output)
        assertEquals(emptyList(), compilation.errors, compilation.output)
    }

    @Test
    fun `encrypt, decrypt and decryptWithNonce compile without the opt-in`() {
        val compilation = compile(
            """
            import dev.eukleis.ciphers.*

            fun callTheOtherFunctions(cipher: Aead, nonce: ByteArray, bytes: ByteArray): List<ByteArray> = listOf(
                cipher.encrypt(bytes),
                cipher.decrypt(bytes),
                cipher.decryptWithNonce(nonce, bytes),
            )
            """.trimIndent(),
        )

        assertEquals(ExitCode.OK, compilation.exitCode, compilation.output)
        assertEquals(emptyList(), compilation.errors, compilation.output)
    }
}
