package org.droidpy.next.data.session

import android.content.Context
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class CrawlerSessionSummary(val host: String, val savedAtMillis: Long, val cookieCount: Int)

/**
 * Encrypted app-private crawler sessions. Revision counters share the same
 * SharedPreferences transaction as saves/deletes to prevent stale-cache races.
 */
internal fun nextCrawlerSessionGlobalRevision(currentGlobalRevision: Long, hostRevisions: Collection<Long>): Long {
    val maxHostRevision = hostRevisions.maxOrNull() ?: 0L
    // revision() exposes global + host revision. After clearAll, the new global
    // value must exceed every value any host could have observed before clearing.
    return Math.addExact(Math.addExact(currentGlobalRevision, maxHostRevision), 1L)
}

object CrawlerSessionStore {
    private const val PREFS_NAME = "droidpy_crawler_sessions_v1"
    private const val KEY_ALIAS = "droidpy.crawler.sessions.v1"
    private const val META_PREFIX = "@meta:"
    private const val REVISION_PREFIX = "@revision:"
    private const val GLOBAL_REVISION_KEY = "@global_revision"
    private const val GCM_TAG_BITS = 128
    private const val IV_BYTES = 12
    private val hostPattern = Regex("[a-z0-9.-]{1,253}")

    private fun preferences(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun normalizedHost(session: JSONObject): String {
        val host = runCatching { Uri.parse(session.optString("url", "")).host }
            .getOrNull()?.lowercase().orEmpty()
        require(host.matches(hostPattern)) { "Session URL must contain a valid host" }
        return host
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    private fun decrypt(encoded: String): JSONObject {
        val packed = Base64.decode(encoded, Base64.NO_WRAP)
        require(packed.size > IV_BYTES) { "Encrypted Session payload is truncated" }
        val iv = packed.copyOfRange(0, IV_BYTES)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return JSONObject(String(cipher.doFinal(packed.copyOfRange(IV_BYTES, packed.size)), Charsets.UTF_8))
    }

    @Synchronized
    fun save(context: Context, session: JSONObject): String {
        val host = normalizedHost(session)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val packed = cipher.iv + cipher.doFinal(session.toString().toByteArray(Charsets.UTF_8))
        val prefs = preferences(context)
        val revision = prefs.getLong(REVISION_PREFIX + host, 0L) + 1L
        val cookieHeader = session.optString("cookie_header", "")
        val cookieCount = if (cookieHeader.isNotBlank()) cookieHeader.split(";").count { it.contains("=") }
            else session.optJSONObject("cookies")?.length() ?: 0
        val metadata = JSONObject().put("saved_at", System.currentTimeMillis()).put("cookie_count", cookieCount)
        check(prefs.edit()
            .putString(host, Base64.encodeToString(packed, Base64.NO_WRAP))
            .putString(META_PREFIX + host, metadata.toString())
            .putLong(REVISION_PREFIX + host, revision)
            .commit()) { "Unable to commit encrypted crawler Session" }
        return host
    }

    /** Atomically reject a browser handoff if its host Session was cleared or replaced. */
    @Synchronized
    fun saveIfRevision(context: Context, session: JSONObject, expectedHost: String, expectedRevision: Long): String? {
        val host = runCatching { normalizedHost(session) }.getOrNull() ?: return null
        if (host != expectedHost.trim().lowercase() || revision(context, host) != expectedRevision) return null
        return save(context, session)
    }

    @Synchronized
    fun load(context: Context, host: String): JSONObject? {
        val normalized = host.trim().lowercase()
        if (!normalized.matches(hostPattern)) return null
        val prefs = preferences(context)
        val encoded = prefs.getString(normalized, null) ?: return null
        return try {
            decrypt(encoded).takeIf { normalizedHost(it) == normalized }
        } catch (_: Exception) {
            prefs.edit().remove(normalized).remove(META_PREFIX + normalized).commit()
            null
        }
    }

    /** Exposes only host, save time and cookie count; never secret values. */
    @Synchronized
    fun list(context: Context): List<CrawlerSessionSummary> {
        val prefs = preferences(context)
        return prefs.all.keys.filter { it.matches(hostPattern) && prefs.getString(it, null) != null }
            .mapNotNull { host ->
                val session = runCatching { decrypt(prefs.getString(host, null) ?: return@mapNotNull null) }.getOrNull()
                    ?: return@mapNotNull null
                if (runCatching { normalizedHost(session) }.getOrNull() != host) return@mapNotNull null
                val metadata = runCatching { JSONObject(prefs.getString(META_PREFIX + host, "{}") ?: "{}") }
                    .getOrDefault(JSONObject())
                val header = session.optString("cookie_header", "")
                val count = metadata.optInt("cookie_count",
                    if (header.isNotBlank()) header.split(";").count { it.contains("=") }
                    else session.optJSONObject("cookies")?.length() ?: 0)
                CrawlerSessionSummary(host, metadata.optLong("saved_at", 0L), count)
            }.sortedByDescending { it.savedAtMillis }
    }

    /** Monotonic host/global revision used by running Python processes to invalidate caches. */
    @Synchronized
    fun revision(context: Context, host: String): Long {
        val prefs = preferences(context)
        val normalized = host.trim().lowercase()
        return prefs.getLong(GLOBAL_REVISION_KEY, 0L) +
            if (normalized.matches(hostPattern)) prefs.getLong(REVISION_PREFIX + normalized, 0L) else 0L
    }

    @Synchronized
    fun delete(context: Context, host: String): Boolean {
        val normalized = host.trim().lowercase()
        if (!normalized.matches(hostPattern)) return false
        val prefs = preferences(context)
        return prefs.edit().remove(normalized).remove(META_PREFIX + normalized)
            .putLong(REVISION_PREFIX + normalized, prefs.getLong(REVISION_PREFIX + normalized, 0L) + 1L)
            .commit()
    }

    @Synchronized
    fun clearAll(context: Context): Boolean {
        val prefs = preferences(context)
        val currentGlobalRevision = prefs.getLong(GLOBAL_REVISION_KEY, 0L)
        val hostRevisions = prefs.all.entries
            .asSequence()
            .filter { it.key.startsWith(REVISION_PREFIX) }
            .mapNotNull { it.value as? Long }
            .toList()
        val nextRevision = nextCrawlerSessionGlobalRevision(currentGlobalRevision, hostRevisions)
        val cleared = prefs.edit().clear().putLong(GLOBAL_REVISION_KEY, nextRevision).commit()
        runCatching {
            val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (keyStore.containsAlias(KEY_ALIAS)) keyStore.deleteEntry(KEY_ALIAS)
        }
        return cleared
    }
}
