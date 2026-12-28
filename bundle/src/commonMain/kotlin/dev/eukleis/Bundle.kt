// The bundle only re-exports the other modules and has no code of its own.
// Kotlin/Native writes no klib for a module without sources, and publishing then fails,
// so this file has to stay.
package dev.eukleis
