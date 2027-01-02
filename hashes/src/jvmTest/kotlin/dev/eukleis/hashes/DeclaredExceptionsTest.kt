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
            // The folders below hold only internal code, which is public in the class files.
            .filter { it.extension == "class" && it.parentFile.name == "hashes" }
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
                "Hashes.keccak256(byte[])",
                "Hashes.sha256(byte[])",
                "Hashes.sha3_224(byte[])",
                "Hashes.sha3_256(byte[])",
                "Hashes.sha3_384(byte[])",
                "Hashes.sha3_512(byte[])",
                "Hashes.sha512(byte[])",
                "Hashes.shake128(byte[], int) throws IllegalArgumentException",
                "Hashes.shake256(byte[], int) throws IllegalArgumentException",
                "HmacSha256(byte[])",
                "HmacSha256.copy() throws IllegalStateException",
                "HmacSha256.digest() throws IllegalStateException",
                "HmacSha256.update(byte[]) throws IllegalStateException",
                "HmacSha256.update(byte[], int) throws IllegalStateException, IndexOutOfBoundsException",
                "HmacSha256.update(byte[], int, int) throws IllegalStateException, IndexOutOfBoundsException",
                "Keccak256()",
                // An internal constructor is public in the class file, here and below. Kotlin code cannot call it.
                "KeccakHash(Sponge, int, Function1)",
                "KeccakHash.copy() throws IllegalStateException",
                "KeccakHash.digest() throws IllegalStateException",
                "KeccakHash.update(byte[]) throws IllegalStateException",
                "KeccakHash.update(byte[], int) throws IllegalStateException, IndexOutOfBoundsException",
                "KeccakHash.update(byte[], int, int) throws IllegalStateException, IndexOutOfBoundsException",
                "Sha256()",
                "Sha256(Sha256Algorithm)",
                "Sha256.copy() throws IllegalStateException",
                "Sha256.digest() throws IllegalStateException",
                "Sha256.update(byte[]) throws IllegalStateException",
                "Sha256.update(byte[], int) throws IllegalStateException, IndexOutOfBoundsException",
                "Sha256.update(byte[], int, int) throws IllegalStateException, IndexOutOfBoundsException",
                "Sha3_224()",
                "Sha3_256()",
                "Sha3_384()",
                "Sha3_512()",
                "Sha512()",
                "Sha512.copy() throws IllegalStateException",
                "Sha512.digest() throws IllegalStateException",
                "Sha512.update(byte[]) throws IllegalStateException",
                "Sha512.update(byte[], int) throws IllegalStateException, IndexOutOfBoundsException",
                "Sha512.update(byte[], int, int) throws IllegalStateException, IndexOutOfBoundsException",
                "Shake(Sponge, Function1)",
                "Shake.copy() throws IllegalStateException",
                "Shake.digest(int) throws IllegalArgumentException, IllegalStateException",
                "Shake.squeeze(int) throws IllegalArgumentException, IllegalStateException",
                "Shake.update(byte[]) throws IllegalStateException",
                "Shake.update(byte[], int) throws IllegalStateException, IndexOutOfBoundsException",
                "Shake.update(byte[], int, int) throws IllegalStateException, IndexOutOfBoundsException",
                "Shake128()",
                "Shake256()",
            ),
            visible,
            "For a new function, also go through \"Adding an algorithm\" in docs/conventions.md.",
        )
    }

    private fun isVisible(modifiers: Int, isSynthetic: Boolean): Boolean = Modifier.isPublic(modifiers) && !isSynthetic

    private fun signature(executable: Executable): String {
        val parameters = executable.parameterTypes.joinToString { it.simpleName }
        val exceptions = executable.exceptionTypes.map { it.simpleName }.sorted()
        return "($parameters)" + if (exceptions.isEmpty()) "" else " throws ${exceptions.joinToString()}"
    }
}
