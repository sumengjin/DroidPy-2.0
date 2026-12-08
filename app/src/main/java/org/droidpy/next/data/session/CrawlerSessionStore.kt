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

/**
 * App-private encrypted storage for browser sessions handed to Python.
 * Cookie values and web-storage contents are never written as plaintext files.
 */
object CrawlerSessionStore {
    private const val PREFS_NAME = "droidpy_crawler_sessions_v1"
    private const val KEY_ALIAS = "droidpy.crawler.sessions.v1"
    private const val GCM_TAG_BITS = 128
    private const val IV_BYTES = 12

    private fun preferences(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun normalizedHost(session: JSONObject): String {
        val host = runCatching { Uri.parse(session.optString("url", "")).host }
            .getOrNull()?.lowercase().orEmpty()
        require(host.matches(Regex("[a-z0-9.-]{1,253}"))) {
            "Session URL must contain a valid host"
        }
        return host
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    @Synchronized
    fun save(context: Context, session: JSONObject): String {
        val host = normalizedHost(session)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val encrypted = cipher.doFinal(session.toString().toByteArray(Charsets.UTF_8))
        val packed = cipher.iv + encrypted
        check(preferences(context).edit()
            .putString(host, Base64.encodeToString(packed, Base64.NO_WRAP))
            .commit()) { "Unable to commit encrypted crawler Session" }
        return host
    }

    @Synchronized
    fun load(context: Context, host: String): JSONObject? {
        val normalized = host.trim().lowercase()
        if (!normalized.matches(Regex("[a-z0-9.-]{1,253}"))) return null
        val encoded = preferences(context).getString(normalized, null) ?: return null
        return try {
            val packed = Base64.decode(encoded, Base64.NO_WRAP)
            require(packed.size > IV_BYTES) { "Encrypted Session payload is truncated" }
            val iv = packed.copyOfRange(0, IV_BYTES)
            val ciphertext = packed.copyOfRange(IV_BYTES, packed.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            JSONObject(String(cipher.doFinal(ciphertext), Charsets.UTF_8)).takeIf {
                normalizedHost(it) == normalized
            }
        } catch (_: Exception) {
            // A corrupted or invalidated key must never return partially decoded secrets.
            preferences(context).edit().remove(normalized).commit()
            null
        }
    }

    @Synchronized
    fun delete(context: Context, host: String): Boolean =
        preferences(context).edit().remove(host.trim().lowercase()).commit()

    @Synchronized
    fun clearAll(context: Context): Boolean {
        val cleared = preferences(context).edit().clear().commit()
        runCatching {
            val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (keyStore.containsAlias(KEY_ALIAS)) keyStore.deleteEntry(KEY_ALIAS)
        }
        return cleared
    }
}
