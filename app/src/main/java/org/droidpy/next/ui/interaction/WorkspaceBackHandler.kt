package org.droidpy.next.ui.interaction

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable

/**
 * One registration point for every native workspace Back action.
 *
 * Nested destinations register their own callback while visible; Compose's
 * callback dispatcher therefore resolves the topmost active surface first.
 * Root-only double-back exit remains owned by MainActivity.
 */
@Composable
fun WorkspaceBackHandler(
    enabled: Boolean = true,
    onBack: () -> Unit
) {
    BackHandler(enabled = enabled, onBack = onBack)
}
