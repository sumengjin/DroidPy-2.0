package org.droidpy.next.ui.interaction

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Owners and priorities mirror the legacy workspace gesture contract while
 * giving the native Compose surfaces the same explicit arbitration rules.
 * Higher priority may preempt lower priority; release is owner-scoped.
 */
enum class GestureOwner(val priority: Int) {
    WORKSPACE_NAVIGATION(10),
    TERMINAL_CONTENT(40),
    EDITOR_CONTENT(40),
    EDITOR_SYMBOL_STRIP(70),
    TABLET_DIVIDER(70),
    OVERLAY(100),

    // Compatibility aliases for existing native call sites.
    WORKSPACE(10),
    SYMBOL_STRIP(70),
    EDITOR(40),
    DIVIDER(70),
    SYSTEM(100),
}

@Stable
class GestureCoordinator {
    var activeOwner: GestureOwner? by mutableStateOf(null)
        private set

    fun tryAcquire(owner: GestureOwner): Boolean {
        val current = activeOwner
        if (current == null || current == owner || owner.priority > current.priority) {
            activeOwner = owner
            return true
        }
        return false
    }

    fun owns(owner: GestureOwner): Boolean = activeOwner == owner

    fun release(owner: GestureOwner) {
        if (activeOwner == owner) activeOwner = null
    }

    fun cancelAll() {
        activeOwner = null
    }
}
