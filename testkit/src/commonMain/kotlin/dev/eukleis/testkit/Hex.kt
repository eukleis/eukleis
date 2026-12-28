package dev.eukleis.testkit

/** Decodes a hex test vector. Whitespace is ignored so long vectors can span lines. */
public fun hex(value: String): ByteArray = value.filterNot(Char::isWhitespace).hexToByteArray()
