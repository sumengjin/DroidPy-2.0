package org.droidpy.next.network

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persists non-secret egress profile metadata.
 *
 * Proxy usernames and passwords must only be stored by EgressCredentialStore.
 * This store keeps opaque credential references and never serializes secrets.
 */
object EgressProfileStore {
    private const val PREFERENCES_NAME = "droidpy_network_egress_v1"
    private const val PROFILES_KEY = "profiles"
    private const val ACTIVE_PROFILE_KEY = "active_profile_id"

    private fun preferences(context: Context) =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    internal fun encodeProfiles(profiles: Collection<EgressProfile>): String {
        val ids = HashSet<String>()
        val array = JSONArray()
        profiles.forEach { profile ->
            require(ids.add(profile.id)) { "Duplicate egress profile id" }
            array.put(
                JSONObject()
                    .put("id", profile.id)
                    .put("displayName", profile.displayName)
                    .put("type", profile.type.name)
                    .put("host", profile.host)
                    .put("port", profile.port)
                    .put("credentialRef", profile.credentialRef)
                    .put("requiredEntry", profile.requiredEntry?.name)
                    .put("failurePolicy", profile.failurePolicy.name)
                    .put("enabled", profile.enabled)
            )
        }
        return array.toString()
    }

    internal fun decodeProfiles(encoded: String): List<EgressProfile> {
        val array = JSONArray(encoded)
        val profiles = ArrayList<EgressProfile>(array.length())
        val ids = HashSet<String>()
        for (index in 0 until array.length()) {
            val item = array.getJSONObject(index)
            val profile = EgressProfile(
                id = item.getString("id"),
                displayName = item.getString("displayName"),
                type = EgressType.valueOf(item.getString("type")),
                host = item.optString("host").takeIf { it.isNotBlank() && it != "null" },
                port = if (item.isNull("port")) null else item.getInt("port"),
                credentialRef = item.optString("credentialRef")
                    .takeIf { it.isNotBlank() && it != "null" },
                requiredEntry = item.optString("requiredEntry")
                    .takeIf { it.isNotBlank() && it != "null" }
                    ?.let(EntryTransport::valueOf),
                failurePolicy = ProxyFailurePolicy.valueOf(
                    item.optString("failurePolicy", ProxyFailurePolicy.FAIL_CLOSED.name)
                ),
                enabled = item.optBoolean("enabled", true)
            )
            require(ids.add(profile.id)) { "Duplicate egress profile id" }
            profiles += profile
        }
        return profiles
    }

    @Synchronized
    fun list(context: Context): List<EgressProfile> {
        val encoded = preferences(context).getString(PROFILES_KEY, null) ?: return emptyList()
        // Corrupt or incompatible configuration must not be partially applied.
        return runCatching { decodeProfiles(encoded) }.getOrDefault(emptyList())
    }

    @Synchronized
    fun save(context: Context, profile: EgressProfile): Boolean {
        val current = list(context).filterNot { it.id == profile.id } + profile
        val editor = preferences(context).edit().putString(PROFILES_KEY, encodeProfiles(current))
        return editor.commit()
    }

    /** Returns the persisted selection even when its profile is missing or disabled. */
    @Synchronized
    fun selectedId(context: Context): String? =
        preferences(context).getString(ACTIVE_PROFILE_KEY, null)

    @Synchronized
    fun active(context: Context): EgressProfile? {
        val activeId = selectedId(context) ?: return null
        return list(context).firstOrNull { it.id == activeId && it.enabled }
    }

    @Synchronized
    fun setActive(context: Context, profileId: String?): Boolean {
        val prefs = preferences(context)
        if (profileId == null) {
            return prefs.edit().remove(ACTIVE_PROFILE_KEY).commit()
        }
        val profile = list(context).firstOrNull { it.id == profileId && it.enabled }
            ?: return false
        return prefs.edit().putString(ACTIVE_PROFILE_KEY, profile.id).commit()
    }

    @Synchronized
    fun delete(context: Context, profileId: String): Boolean {
        val prefs = preferences(context)
        val remaining = list(context).filterNot { it.id == profileId }
        val editor = prefs.edit().putString(PROFILES_KEY, encodeProfiles(remaining))
        if (prefs.getString(ACTIVE_PROFILE_KEY, null) == profileId) {
            editor.remove(ACTIVE_PROFILE_KEY)
        }
        return editor.commit()
    }
}
