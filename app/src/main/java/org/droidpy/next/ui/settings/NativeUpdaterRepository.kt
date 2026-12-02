package org.droidpy.next.ui.settings

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class NativeUpdateAsset(
    val name: String,
    val sizeBytes: Long,
    val downloadUrl: String,
    val sha256: String?
)

data class NativeReleaseInfo(
    val tagName: String,
    val version: String,
    val title: String,
    val notes: String,
    val publishedAt: String,
    val prerelease: Boolean,
    val asset: NativeUpdateAsset?
)

data class NativeUpdateCheckResult(
    val currentVersion: String,
    val latest: NativeReleaseInfo?,
    val hasUpdate: Boolean
)

object NativeUpdaterRepository {
    // Kept internal to the updater. The native UI never exposes repository or API URLs.
    private const val RELEASES_ENDPOINT = "https://api.github.com/repos/sumengjin/DroidPy-2.0/releases?per_page=30"

    suspend fun checkForUpdates(currentVersion: String, includePrerelease: Boolean = false): NativeUpdateCheckResult =
        withContext(Dispatchers.IO) {
            val connection = (URL(RELEASES_ENDPOINT).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 20_000
                requestMethod = "GET"
                useCaches = false
                setRequestProperty("Cache-Control", "no-cache")
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "DroidPy-Android-Updater")
            }
            try {
                val code = connection.responseCode
                if (code !in 200..299) throw IOException("更新檢查失敗（HTTP $code）")
                val payload = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val releases = JSONArray(payload)
                val parsed = buildList {
                    for (index in 0 until releases.length()) {
                        val item = releases.optJSONObject(index) ?: continue
                        if (item.optBoolean("draft", false)) continue
                        val tag = item.optString("tag_name").trim()
                        val version = normalizeVersion(tag)
                        if (!VERSION_PATTERN.matches(version)) continue
                        val assets = item.optJSONArray("assets") ?: JSONArray()
                        val apkAssets = buildList {
                            for (assetIndex in 0 until assets.length()) {
                                val rawAsset = assets.optJSONObject(assetIndex) ?: continue
                                val name = rawAsset.optString("name")
                                val url = rawAsset.optString("browser_download_url")
                                if (!name.endsWith(".apk", ignoreCase = true) || url.isBlank()) continue
                                if (!name.contains("arm64", ignoreCase = true)) continue
                                val digestRaw = rawAsset.optString("digest").takeIf { it.startsWith("sha256:", true) }
                                add(
                                    NativeUpdateAsset(
                                        name = name,
                                        sizeBytes = rawAsset.optLong("size", 0L),
                                        downloadUrl = url,
                                        sha256 = digestRaw?.substringAfter(":")?.lowercase(Locale.US)
                                    )
                                )
                            }
                        }
                        val preferredName = "DroidPy-arm64-$tag.apk"
                        add(
                            NativeReleaseInfo(
                                tagName = tag,
                                version = version,
                                title = item.optString("name").ifBlank { tag },
                                notes = extractReleaseNotes(item.optString("body")),
                                publishedAt = item.optString("published_at"),
                                prerelease = item.optBoolean("prerelease", false),
                                asset = apkAssets.firstOrNull { it.name == preferredName } ?: apkAssets.firstOrNull()
                            )
                        )
                    }
                }
                val latest = parsed.filter { includePrerelease == it.prerelease }
                    .maxWithOrNull { a, b -> compareVersions(a.version, b.version) }
                NativeUpdateCheckResult(
                    currentVersion = normalizeVersion(currentVersion),
                    latest = latest,
                    hasUpdate = latest != null && compareVersions(latest.version, currentVersion) > 0
                )
            } finally {
                connection.disconnect()
            }
        }

    fun normalizeVersion(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V").substringBefore('-').substringBefore('+')

    fun compareVersions(first: String, second: String): Int {
        val a = normalizeVersion(first).split('.').map { it.toLongOrNull() ?: 0L }
        val b = normalizeVersion(second).split('.').map { it.toLongOrNull() ?: 0L }
        for (index in 0 until maxOf(a.size, b.size, 3)) {
            val left = a.getOrElse(index) { 0L }
            val right = b.getOrElse(index) { 0L }
            if (left != right) return left.compareTo(right)
        }
        return 0
    }

    private fun extractReleaseNotes(body: String): String {
        val lines = body.lines()
        val start = lines.indexOfFirst { Regex("^## \\[\\d+\\.\\d+\\.\\d+\\](?:\\s|$)").containsMatchIn(it) }
        if (start < 0) return body.trim()
        val next = (start + 1 until lines.size).firstOrNull { lines[it].startsWith("## [") } ?: lines.size
        return lines.subList(start, next).joinToString("\n").trim()
    }

    private val VERSION_PATTERN = Regex("^\\d+\\.\\d+\\.\\d+$")
}
