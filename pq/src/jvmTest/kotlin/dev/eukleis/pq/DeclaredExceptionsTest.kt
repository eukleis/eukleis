package dev.eukleis.pq

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A class file names the exceptions of a function only when the function carries `@Throws`.
 * Kotlin/Native reads the same annotation: without it, the exception ends a Swift program.
 */
class DeclaredExceptionsTest {
    private fun exceptionsOf(type: Class<*>, function: String): List<Class<*>> =
        type.methods.single { it.name == function }.exceptionTypes.toList()

    private val illegalArgument = listOf<Class<*>>(IllegalArgumentException::class.java)
    private val illegalState = listOf<Class<*>>(IllegalStateException::class.java)

    @Test
    fun theFunctionsThatMakeKeysDeclareTheirExceptions() {
        for (type in listOf(MlKem512.PrivateKey::class, MlKem768.PrivateKey::class, MlKem1024.PrivateKey::class)) {
            assertEquals(illegalState, exceptionsOf(type.java, "generate"), "$type")
            assertEquals(illegalArgument, exceptionsOf(type.java, "fromSeed"), "$type")
        }
        for (type in listOf(MlKem512.PublicKey::class, MlKem768.PublicKey::class, MlKem1024.PublicKey::class)) {
            assertEquals(illegalArgument, exceptionsOf(type.java, "fromBytes"), "$type")
        }
    }

    @Test
    fun theFunctionsOfTheKeysDeclareTheirExceptions() {
        assertEquals(illegalState, exceptionsOf(MlKemPublicKey::class.java, "encapsulate"))
        assertEquals(illegalArgument, exceptionsOf(MlKemPrivateKey::class.java, "decapsulate"))
    }
}
