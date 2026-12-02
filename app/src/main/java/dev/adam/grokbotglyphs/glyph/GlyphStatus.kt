package dev.adam.grokbotglyphs.glyph

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Last thing the matrix session did, shown on the setup screen. */
object GlyphStatus {
    private val messages = MutableStateFlow("Matrix idle.")
    val message: StateFlow<String> = messages.asStateFlow()

    fun report(text: String) {
        messages.value = text
    }
}
