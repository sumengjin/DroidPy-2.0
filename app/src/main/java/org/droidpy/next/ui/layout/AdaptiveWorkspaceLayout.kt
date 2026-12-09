package org.droidpy.next.ui.layout

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.zIndex
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import org.droidpy.next.ui.interaction.GestureCoordinator
import org.droidpy.next.ui.interaction.GestureOwner
import org.droidpy.next.ui.theme.DroidPySpace

enum class DroidPyWorkspacePane { EDITOR, TERMINAL }

/** One profile decision shared by the root navigator and adaptive pane layout. */
fun shouldUseLandscapeSplit(isWide: Boolean, splitEnabled: Boolean, isLandscape: Boolean): Boolean =
    isWide && splitEnabled && isLandscape

/** A split tablet exposes both panes; a phone exposes input only on its active pane. */
fun shouldEnableTerminalInput(activePane: DroidPyWorkspacePane, splitLayout: Boolean): Boolean =
    splitLayout || activePane == DroidPyWorkspacePane.TERMINAL

/** Hidden panes in the single-pane phone layout must not retain keyboard focus. */
fun shouldWorkspacePaneAcceptFocus(paneActive: Boolean, splitLayout: Boolean): Boolean =
    splitLayout || paneActive

/** A single-pane switch changes the input owner; split panes remain independently focusable. */
fun shouldClearWorkspaceFocusOnPaneChange(splitLayout: Boolean): Boolean = !splitLayout

/**
 * Divider movement is measured against the width actually shared by the panes.
 * The divider's touch target occupies its own fixed width and is not part of
 * either pane's weight, so it must be excluded from the ratio denominator.
 */
internal fun adjustedWorkspaceSplitRatio(
    currentRatio: Float,
    dragDeltaPx: Float,
    availablePaneWidthPx: Float,
): Float {
    if (!availablePaneWidthPx.isFinite() || availablePaneWidthPx <= 0f) return currentRatio.coerceIn(0.25f, 0.75f)
    return (currentRatio + dragDeltaPx / availablePaneWidthPx).coerceIn(0.25f, 0.75f)
}

@Composable
fun DroidPyAdaptiveWorkspace(
    activePane: DroidPyWorkspacePane,
    editorContent: @Composable () -> Unit,
    terminalContent: @Composable () -> Unit,
    splitEnabled: Boolean = true,
    splitRatio: Float = 0.58f,
    onSplitRatioChange: (Float) -> Unit = {},
    gestureCoordinator: GestureCoordinator,
    modifier: Modifier = Modifier,
) {
    val configuration = LocalConfiguration.current
    val focusManager = LocalFocusManager.current

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val useSplit = shouldUseLandscapeSplit(configuration.smallestScreenWidthDp >= 600, splitEnabled, isLandscape)
        LaunchedEffect(activePane, useSplit) {
            if (shouldClearWorkspaceFocusOnPaneChange(useSplit)) {
                focusManager.clearFocus(force = true)
            }
        }
        val workspaceHeight = maxHeight
        var localSplitRatio by rememberSaveable { mutableFloatStateOf(splitRatio.coerceIn(0.25f, 0.75f)) }
        val latestOnSplitRatioChange by rememberUpdatedState(onSplitRatioChange)
        var dividerGestureOwned by remember { mutableStateOf(false) }
        LaunchedEffect(splitRatio) {
            localSplitRatio = splitRatio.coerceIn(0.25f, 0.75f)
        }
        LaunchedEffect(useSplit) {
            if (!useSplit && dividerGestureOwned) {
                gestureCoordinator.release(GestureOwner.TABLET_DIVIDER)
                dividerGestureOwned = false
            }
        }
        DisposableEffect(gestureCoordinator) {
            onDispose { gestureCoordinator.release(GestureOwner.TABLET_DIVIDER) }
        }

        if (useSplit) {
            val availablePaneWidthPx = with(LocalDensity.current) {
                (maxWidth - DroidPySpace.touchTarget).toPx().coerceAtLeast(1f)
            }

            Row(Modifier.fillMaxSize()) {
                Box(Modifier.weight(localSplitRatio).fillMaxHeight()) {
                    editorContent()
                }
                val dividerDragState = androidx.compose.foundation.gestures.rememberDraggableState { delta ->
                    if (dividerGestureOwned && gestureCoordinator.owns(GestureOwner.TABLET_DIVIDER)) {
                        localSplitRatio = adjustedWorkspaceSplitRatio(
                            currentRatio = localSplitRatio,
                            dragDeltaPx = delta,
                            availablePaneWidthPx = availablePaneWidthPx,
                        )
                        latestOnSplitRatioChange(localSplitRatio)
                    }
                }
                Box(
                    modifier = Modifier
                        .width(DroidPySpace.touchTarget)
                        .fillMaxHeight()
                        .draggable(
                            state = dividerDragState,
                            orientation = Orientation.Horizontal,
                            onDragStarted = {
                                dividerGestureOwned = gestureCoordinator.tryAcquire(GestureOwner.TABLET_DIVIDER)
                            },
                            onDragStopped = {
                                if (dividerGestureOwned) {
                                    gestureCoordinator.release(GestureOwner.TABLET_DIVIDER)
                                    dividerGestureOwned = false
                                }
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    // Keep the divider lane transparent so the shared 3D backdrop
                    // remains visible. Only the short frosted handle is rendered.
                    Box(
                        Modifier
                            .align(Alignment.Center)
                            .offset(y = workspaceHeight * 0.16f)
                            .width(4.dp)
                            .height(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f)),
                    )
                }
                Box(Modifier.weight(1f - localSplitRatio).fillMaxHeight()) {
                    terminalContent()
                }
            }
        } else {
            // Keep both panes at stable composition call sites. Calling terminalContent()
            // from opposite branches recreates its AndroidView whenever activePane changes,
            // even though both branches appear to keep the inactive pane composed.
            // Stable slots retain the native TerminalView/PTY attachment across tab changes.
            Box(Modifier.fillMaxSize()) {
                val terminalActive = activePane == DroidPyWorkspacePane.TERMINAL
                Box(
                    Modifier.fillMaxSize()
                        .alpha(if (terminalActive) 1f else 0f)
                        .zIndex(if (terminalActive) 1f else 0f)
                        .then(if (terminalActive) Modifier else Modifier.clearAndSetSemantics {}),
                ) {
                    terminalContent()
                }
                val editorActive = activePane == DroidPyWorkspacePane.EDITOR
                Box(
                    Modifier.fillMaxSize()
                        .alpha(if (editorActive) 1f else 0f)
                        .zIndex(if (editorActive) 1f else 0f)
                        .focusProperties {
                            canFocus = shouldWorkspacePaneAcceptFocus(editorActive, useSplit)
                        }
                        .then(if (editorActive) Modifier else Modifier.clearAndSetSemantics {}),
                ) {
                    editorContent()
                }
            }
        }
    }
}
