package org.droidpy.next.ui.settings

data class NativeEditorSaveUiState(
    val requestId: String,
    val status: String,
    val savedAtMillis: Long = 0L
)
