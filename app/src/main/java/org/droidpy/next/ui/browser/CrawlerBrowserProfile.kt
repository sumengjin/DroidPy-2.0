package org.droidpy.next.ui.browser

import android.content.Context
import android.util.Log
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewFeature
import java.util.UUID

/**
 * Gives every crawler-browser opening a disposable WebView profile.
 *
 * The pending-name journal lets the next browser launch retry cleanup if Android
 * kills the app before Compose releases the WebView.
 */
internal object CrawlerBrowserProfile {
    private const val TAG = "DroidPyBrowserProfile"
    private const val PREFS_NAME = "droidpy_crawler_browser"
    private const val PENDING_KEY = "pending_profile_cleanup"
    private const val PROFILE_PREFIX = "droidpy-crawler-"

    data class Session(
        val name: String,
        val pendingCleanupFailures: Int
    )

    fun begin(context: Context): Session {
        check(isSupported()) {
            "目前的 Android System WebView 不支援獨立瀏覽資料區。為避免沿用舊登入資料，請先更新 Android System WebView。"
        }

        val pendingFailures = retryPending(context)
        val profileName = PROFILE_PREFIX + UUID.randomUUID().toString().replace("-", "")
        val pending = readPending(context).apply { add(profileName) }
        check(
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putStringSet(PENDING_KEY, pending)
                .commit()
        ) {
            "無法安全記錄瀏覽資料清理狀態，因此已停止開啟瀏覽器。"
        }
        return Session(profileName, pendingFailures)
    }

    fun isSupported(): Boolean =
        WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)

    /**
     * Must be called only after the associated WebView has been destroyed.
     * ProfileStore schedules profile-data deletion; Chromium may finish disk
     * cleanup asynchronously. A new random profile is always used next time.
     */
    fun deleteAfterWebViewDestroyed(context: Context, profileName: String): Boolean {
        if (!profileName.startsWith(PROFILE_PREFIX)) return false
        return try {
            ProfileStore.getInstance().deleteProfile(profileName)
            removePending(context, profileName)
            true
        } catch (error: Exception) {
            Log.e(TAG, "Profile cleanup request failed; will retry on next browser launch", error)
            false
        }
    }

    private fun retryPending(context: Context): Int {
        val pending = readPending(context)
        if (pending.isEmpty()) return 0

        val store = ProfileStore.getInstance()
        var failures = 0
        pending.forEach { profileName ->
            try {
                store.deleteProfile(profileName)
                removePending(context, profileName)
            } catch (error: Exception) {
                failures++
                Log.w(TAG, "Pending profile cleanup will be retried: $profileName", error)
            }
        }
        return failures
    }

    private fun readPending(context: Context): MutableSet<String> {
        val stored = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet(PENDING_KEY, emptySet())
            .orEmpty()
        return stored.filter { it.startsWith(PROFILE_PREFIX) }.toMutableSet()
    }

    private fun removePending(context: Context, profileName: String) {
        val pending = readPending(context)
        pending.remove(profileName)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(PENDING_KEY, pending)
            .commit()
    }
}
