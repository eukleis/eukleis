@file:OptIn(ExperimentalForeignApi::class)

package dev.eukleis.ciphers

import kotlinx.cinterop.CValuesRef
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.refTo

/** The address of the first byte, for C code. An empty array has none, and [refTo] throws for it. */
internal fun ByteArray.start(): CValuesRef<*>? = if (isEmpty()) null else refTo(0)
