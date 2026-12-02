package org.droidpy.next.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

/**
 * Reads Android's active network and optionally checks the public IP seen by
 * a remote endpoint. Call from a worker thread; this class performs blocking IO.
 *
 * The IP endpoint is injectable so deployments can use a trusted provider or
 * self-hosted endpoint. The result describes the system route only; a future
 * proxy adapter must perform the same check through its own configured client.
 */
class NetworkDiagnostics(context: Context) {
    private val connectivityManager =
        context.applicationContext.getSystemService(ConnectivityManager::class.java)

    fun inspectActiveTransport(): NetworkObservation {
        val now = System.currentTimeMillis()
        val network = connectivityManager.activeNetwork
            ?: return NetworkObservation(
                entryTransport = EntryTransport.UNKNOWN,
                systemVpnActive = false,
                internetCapability = false,
                validatedNetwork = false,
                checkedAtEpochMillis = now,
                diagnosticMessage = "No active Android network"
            )

        val caps = connectivityManager.getNetworkCapabilities(network)
            ?: return NetworkObservation(
                entryTransport = EntryTransport.UNKNOWN,
                systemVpnActive = false,
                internetCapability = false,
                validatedNetwork = false,
                checkedAtEpochMillis = now,
                diagnosticMessage = "Network capabilities unavailable"
            )

        val vpn = caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        val transport = when {
            vpn -> EntryTransport.SYSTEM_VPN
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> EntryTransport.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> EntryTransport.CELLULAR
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> EntryTransport.ETHERNET
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI_AWARE) -> EntryTransport.OTHER
            else -> EntryTransport.OTHER
        }

        return NetworkObservation(
            entryTransport = transport,
            systemVpnActive = vpn,
            internetCapability = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
            validatedNetwork = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
            checkedAtEpochMillis = now
        )
    }

    /**
     * Checks the public address visible to the supplied endpoint over the
     * Android system route. This is not an IP reputation verdict.
     */
    fun checkSystemRoutePublicIp(endpoint: String): String {
        val parsedEndpoint = URL(endpoint)
        require(parsedEndpoint.protocol.equals("https", ignoreCase = true)) {
            "IP diagnostic endpoint must use HTTPS"
        }
        val connection = (parsedEndpoint.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = DEFAULT_TIMEOUT_MS
            readTimeout = DEFAULT_TIMEOUT_MS
            instanceFollowRedirects = false
            setRequestProperty("Accept", "text/plain")
            setRequestProperty("Cache-Control", "no-cache")
        }

        try {
            val status = connection.responseCode
            require(status in 200..299) { "IP check endpoint returned HTTP $status" }
            val body = BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8))
                .use { it.readText() }
                .trim()
            require(body.length in 2..64 && body.matches(Regex("[0-9a-fA-F:.]+"))) {
                "IP check endpoint returned an invalid response"
            }
            java.net.InetAddress.getByName(body)
            return body
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private const val DEFAULT_TIMEOUT_MS = 8_000
    }
}
