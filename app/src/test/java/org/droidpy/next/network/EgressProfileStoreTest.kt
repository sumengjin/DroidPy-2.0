package org.droidpy.next.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class EgressProfileStoreTest {
    @Test
    fun roundTripPreservesProfileMetadataAndOpaqueCredentialReference() {
        val original = EgressProfile(
            id = "profile-1",
            displayName = "Home proxy",
            type = EgressType.SOCKS5,
            host = "127.0.0.1",
            port = 1080,
            credentialRef = "b1a7d3f0-8c2e-4f10-9a12-123456789abc",
            requiredEntry = EntryTransport.SYSTEM_VPN,
            failurePolicy = ProxyFailurePolicy.FAIL_CLOSED,
            enabled = true
        )

        val decoded = EgressProfileStore.decodeProfiles(
            EgressProfileStore.encodeProfiles(listOf(original))
        )

        assertEquals(listOf(original), decoded)
    }

    @Test
    fun systemRouteAllowsMissingProxyEndpoint() {
        val original = EgressProfile(
            id = "direct",
            displayName = "System route",
            type = EgressType.SYSTEM_ROUTE
        )

        val decoded = EgressProfileStore.decodeProfiles(
            EgressProfileStore.encodeProfiles(listOf(original))
        )

        assertEquals(original, decoded.single())
        assertNull(decoded.single().credentialRef)
    }

    @Test
    fun profileEncodingNeverContainsCredentialValues() {
        val encoded = EgressProfileStore.encodeProfiles(
            listOf(
                EgressProfile(
                    id = "proxy",
                    displayName = "Authenticated proxy",
                    type = EgressType.HTTP_CONNECT,
                    host = "proxy.example.test",
                    port = 8080,
                    credentialRef = "opaque-reference-only"
                )
            )
        )

        assertTrue(encoded.contains("opaque-reference-only"))
        assertFalse(encoded.contains("password"))
        assertFalse(encoded.contains("username"))
    }

    @Test
    fun duplicateProfileIdsAreRejected() {
        val first = EgressProfile("same", "First", EgressType.SYSTEM_ROUTE)
        val second = EgressProfile("same", "Second", EgressType.SYSTEM_ROUTE)

        assertThrows(IllegalArgumentException::class.java) {
            EgressProfileStore.encodeProfiles(listOf(first, second))
        }
    }

    @Test
    fun invalidProfileTypeIsRejectedDuringDecode() {
        val malformed = """[{"id":"bad","displayName":"Bad","type":"UNKNOWN_PROXY"}]"""

        assertThrows(IllegalArgumentException::class.java) {
            EgressProfileStore.decodeProfiles(malformed)
        }
    }
}
