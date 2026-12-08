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
enum class GestureAxis { HORIZONTAL, VERTICAL, UNDETERMINED }

/** Shared touch thresholds, aligned with the original DroidPy interaction contract. */
object GesturePolicy {
    const val TAP_SLOP_DP = 8f
    const val AXIS_LOCK_SLOP_DP = 10f
    const val LONG_PRESS_DELAY_MS = 480L
    const val DOUBLE_TAP_DELAY_MS = 300L
    const val EDGE_BACK_WIDTH_DP = 24f
    const val NAVIGATION_SWIPE_THRESHOLD_DP = 72f
    /** True when a horizontal drag begins in Android's reserved system-back edge region. */
    fun isSystemBackEdge(startX: Float, containerWidth: Float, edgeWidthPx: Float): Boolean =
        startX <= edgeWidthPx || startX >= containerWidth - edgeWidthPx

    fun canStartWorkspaceNavigation(startX: Float, containerWidth: Float, edgeWidthPx: Float): Boolean =
        containerWidth > edgeWidthPx * 2f &&
            !isSystemBackEdge(startX, containerWidth, edgeWidthPx)

    /** Phones use the bottom navigation bar; workspace swipe navigation is reserved for wide layouts. */
    fun allowsWorkspaceNavigationSwipe(isWide: Boolean, useLandscapeSplit: Boolean): Boolean =
        isWide && !useLandscapeSplit
    const val MINIMUM_TOUCH_TARGET_DP = 48
}

fun resolveGestureAxis(deltaX: Float, deltaY: Float, thresholdPx: Float): GestureAxis {
    val x = kotlin.math.abs(deltaX)
    val y = kotlin.math.abs(deltaY)
    if (maxOf(x, y) < thresholdPx || x == y) return GestureAxis.UNDETERMINED
    return if (x > y) GestureAxis.HORIZONTAL else GestureAxis.VERTICAL
}

enum class GestureOwner(val priority: Int) {
    WORKSPACE_NAVIGATION(10),
    TERMINAL_CONTENT(40),
    EDITOR_CONTENT(40),
    EDITOR_SYMBOL_STRIP(70),
    TABLET_DIVIDER(70),
    OVERLAY(100),
    SETTINGS_NAVIGATION(110),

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
        if (current == null || owner.priority > current.priority) {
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


/**
 * Shared two-step exit gate for both Android Back and the workspace back-swipe.
 * Uses monotonic elapsed-realtime values supplied by the Android host.
 */
class DoubleBackExitGate(private val timeoutMs: Long = 2_000L) {
    private var firstBackAtMs: Long? = null

    @Synchronized
    fun registerBack(nowMs: Long): Boolean {
        val previous = firstBackAtMs
        if (previous != null && nowMs >= previous && nowMs - previous <= timeoutMs) {
            firstBackAtMs = null
            return true
        }
        firstBackAtMs = nowMs
        return false
    }

    @Synchronized
    fun reset() {
        firstBackAtMs = null
    }
}
