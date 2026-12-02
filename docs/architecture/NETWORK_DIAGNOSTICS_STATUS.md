# Network Diagnostics Implementation Status

Implemented in this milestone:
- Entry transport data types for system route, Wi-Fi, cellular, Ethernet, VPN, and unknown/other.
- A validated egress profile model for system route, HTTP CONNECT, HTTPS proxy, SOCKS5, and managed relay.
- Explicit fail-closed default for proxy profiles.
- Android active-network inspection using ConnectivityManager / NetworkCapabilities.
- An injectable public-IP diagnostic endpoint for the Android system route, with timeouts and response validation.

Not implemented yet:
- IP reputation/abuse-feed providers, ASN and geolocation lookup.
- DNS leak diagnostics.
- HTTP CONNECT / HTTPS / SOCKS5 transport clients.
- Per-library Python proxy adapters.
- WebView proxy integration and browser/Python route parity tests.
- Secure credential vault backed by Android Keystore.
- User interface for profile management and route comparison.

Important: system-route IP diagnostics do not prove the same exit will be used by a future app-level proxy. Each egress adapter must run its own destination-visible IP check. A VPN transport label is not an IP reputation verdict.
