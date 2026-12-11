package org.droidpy.next.network

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import android.util.Base64
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores optional upstream-proxy credentials encrypted with an Android Keystore key.
 *
 * Only opaque credential references belong in EgressProfile. Credential values
 * are never written to SharedPreferences, shared storage, or diagnostic logs.
 */
data class EgressCredentials(
    val username: String,
    val password: String
)

object EgressCredentialStore {
    private const val KEY_ALIAS = "droidpy.network.egress.credentials.v1"
    private const val DIRECTORY_NAME = "network-egress-credentials"
    private const val FILE_SUFFIX = ".credential"
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128
    private val referencePattern = Regex("[0-9a-fA-F-]{36}")

    private fun directory(context: Context): File {
        val dir = File(context.applicationContext.filesDir, DIRECTORY_NAME)
        if (!dir.exists() && !dir.mkdirs()) {
            throw IllegalStateException("Unable to create private network credential storage")
        }
        check(dir.isDirectory) { "Network credential storage is not a directory" }
        return dir
    }

    private fun normalizedReference(reference: String): String {
        val value = reference.trim().lowercase()
        require(referencePattern.matches(value)) { "Invalid credential reference" }
        UUID.fromString(value)
        return value
    }

    private fun file(context: Context, reference: String) =
        AtomicFile(File(directory(context), normalizedReference(reference) + FILE_SUFFIX))

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            "AndroidKeyStore"
        )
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

    private fun encrypt(reference: String, credentials: EgressCredentials): ByteArray {
        val payload = JSONObject()
            .put("username", credentials.username)
            .put("password", credentials.password)
            .toString()
            .toByteArray(Charsets.UTF_8)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        cipher.updateAAD(reference.toByteArray(Charsets.UTF_8))
        return cipher.iv + cipher.doFinal(payload)
    }

    private fun decrypt(reference: String, packed: ByteArray): EgressCredentials {
        require(packed.size > IV_BYTES) { "Encrypted credential payload is truncated" }
        val iv = packed.copyOfRange(0, IV_BYTES)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            secretKey(),
            GCMParameterSpec(GCM_TAG_BITS, iv)
        )
        cipher.updateAAD(reference.toByteArray(Charsets.UTF_8))
        val json = JSONObject(
            String(cipher.doFinal(packed.copyOfRange(IV_BYTES, packed.size)), Charsets.UTF_8)
        )
        return EgressCredentials(
            username = json.getString("username"),
            password = json.getString("password")
        )
    }

    private fun writeAtomic(target: AtomicFile, bytes: ByteArray) {
        var output: FileOutputStream? = null
        try {
            output = target.startWrite()
            output.write(bytes)
            target.finishWrite(output)
        } catch (error: Exception) {
            if (output != null) runCatching { target.failWrite(output) }
            throw error
        }
    }

    /** Saves credentials and returns an opaque UUID reference for EgressProfile. */
    @Synchronized
    fun save(context: Context, credentials: EgressCredentials): String {
        require(credentials.username.isNotBlank() || credentials.password.isNotBlank()) {
            "At least one credential field must be provided"
        }
        val reference = UUID.randomUUID().toString()
        val encrypted = encrypt(reference, credentials)
        writeAtomic(file(context, reference), encrypted)
        return reference
    }

    /** Returns null when the reference does not exist; decryption errors fail closed. */
    @Synchronized
    fun load(context: Context, credentialRef: String): EgressCredentials? {
        val reference = runCatching { normalizedReference(credentialRef) }.getOrNull() ?: return null
        val target = file(context, reference)
        if (!target.baseFile.exists() && !File(target.baseFile.path + ".bak").exists()) {
            return null
        }
        return runCatching {
            decrypt(reference, target.readFully())
        }.getOrNull()
    }

    @Synchronized
    fun delete(context: Context, credentialRef: String): Boolean {
        val reference = runCatching { normalizedReference(credentialRef) }.getOrNull() ?: return false
        val target = file(context, reference)
        return runCatching {
            target.delete()
            !target.baseFile.exists() && !File(target.baseFile.path + ".bak").exists()
        }.getOrDefault(false)
    }
}
