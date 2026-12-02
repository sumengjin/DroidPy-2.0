package org.droidpy.next.network

/**
 * Describes the Android transport observed by DroidPy. A system VPN is owned
 * by its provider; DroidPy records its presence but does not take it over.
 */
enum class EntryTransport {
    SYSTEM_DEFAULT,
    WIFI,
    CELLULAR,
    ETHERNET,
    SYSTEM_VPN,
    OTHER,
    UNKNOWN
}

enum class EgressType {
    SYSTEM_ROUTE,
    HTTP_CONNECT,
    HTTPS_PROXY,
    SOCKS5,
    MANAGED_RELAY
}

enum class ProxyFailurePolicy {
    FAIL_CLOSED,
    ALLOW_SYSTEM_ROUTE
}

/**
 * Credentials are represented by an opaque secure-storage reference.
 * Never place a password or a credential-bearing proxy URL in this model.
 */
data class EgressProfile(
    val id: String,
    val displayName: String,
    val type: EgressType,
    val host: String? = null,
    val port: Int? = null,
    val credentialRef: String? = null,
    val requiredEntry: EntryTransport? = null,
    val failurePolicy: ProxyFailurePolicy = ProxyFailurePolicy.FAIL_CLOSED,
    val enabled: Boolean = true
) {
    init {
        require(id.isNotBlank()) { "Profile id must not be blank" }
        require(displayName.isNotBlank()) { "Profile name must not be blank" }
        if (type != EgressType.SYSTEM_ROUTE) {
            require(!host.isNullOrBlank()) { "Proxy host is required" }
            require(port != null && port in 1..65535) { "Valid proxy port is required" }
        }
        require(port == null || port in 1..65535) { "Proxy port is invalid" }
    }
}

data class NetworkObservation(
    val entryTransport: EntryTransport,
    val systemVpnActive: Boolean,
    val internetCapability: Boolean,
    val validatedNetwork: Boolean,
    val observedPublicIp: String? = null,
    val checkedAtEpochMillis: Long,
    val diagnosticMessage: String? = null
)
