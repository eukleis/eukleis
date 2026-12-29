package dev.eukleis.hashes

import java.io.File
import java.lang.reflect.Executable
import java.lang.reflect.Modifier
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A class file names the exceptions of a function only when the function carries `@Throws`.
 * Kotlin/Native reads the same annotation: without it, the exception ends a Swift program.
 */
class DeclaredExceptionsTest {
    @Test
    fun theClassFilesShowThePublicFunctionsWithTheirExceptions() {
        val classFiles = File(Sha256::class.java.protectionDomain.codeSource.location.toURI())
        val visible = classFiles.walkTopDown()
            .filter { it.extension == "class" }
            .map { Class.forName(it.relativeTo(classFiles).path.removeSuffix(".class").replace(File.separatorChar, '.')) }
            .filter { isVisible(it.modifiers, it.isSynthetic) }
            .flatMap { type ->
                val constructors = type.declaredConstructors.map { it to type.simpleName }
                val methods = type.declaredMethods.map { it to "${type.simpleName}.${it.name}" }
                (constructors + methods)
                    .filter { (executable, _) -> isVisible(executable.modifiers, executable.isSynthetic) }
                    .map { (executable, name) -> name + signature(executable) }
            }
            .sorted()
            .toList()

        assertEquals(
            listOf(
                "Hashes.hkdfSha256(byte[], byte[], byte[], int) throws IllegalArgumentException",
                "Hashes.hkdfSha256Expand(byte[], byte[], int) throws IllegalArgumentException",
                "Hashes.hkdfSha256Extract(byte[], byte[])",
                "Hashes.hmacSha256(byte[], byte[])",
                "Hashes.sha256(byte[])",
                "HmacSha256(byte[])",
                "HmacSha256.copy() throws IllegalStateException",
                "HmacSha256.digest() throws IllegalStateException",
                "HmacSha256.update(byte[]) throws IllegalStateException, IndexOutOfBoundsException",
                "HmacSha256.update(byte[], int) throws IllegalStateException, IndexOutOfBoundsException",
                "HmacSha256.update(byte[], int, int) throws IllegalStateException, IndexOutOfBoundsException",
                "Sha256()",
                "Sha256.copy() throws IllegalStateException",
                "Sha256.digest() throws IllegalStateException",
                "Sha256.update(byte[]) throws IllegalStateException, IndexOutOfBoundsException",
                "Sha256.update(byte[], int) throws IllegalStateException, IndexOutOfBoundsException",
                "Sha256.update(byte[], int, int) throws IllegalStateException, IndexOutOfBoundsException",
            ),
            visible,
        )
    }

    private fun isVisible(modifiers: Int, isSynthetic: Boolean): Boolean = Modifier.isPublic(modifiers) && !isSynthetic

    private fun signature(executable: Executable): String {
        val parameters = executable.parameterTypes.joinToString { it.simpleName }
        val exceptions = executable.exceptionTypes.map { it.simpleName }.sorted()
        return "($parameters)" + if (exceptions.isEmpty()) "" else " throws ${exceptions.joinToString()}"
    }
}
