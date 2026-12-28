package dev.eukleis.core

/**
 * Marks declarations that are public only so that other Eukleis modules can call them.
 *
 * They can change or disappear in any release. Do not opt in from application code.
 */
@RequiresOptIn(
    message = "Internal to Eukleis. It can change or disappear in any release.",
    level = RequiresOptIn.Level.ERROR,
)
@Retention(AnnotationRetention.BINARY)
@Target(
    AnnotationTarget.CLASS,
    AnnotationTarget.FUNCTION,
    AnnotationTarget.PROPERTY,
    AnnotationTarget.CONSTRUCTOR,
    AnnotationTarget.TYPEALIAS,
)
public annotation class InternalEukleisApi
