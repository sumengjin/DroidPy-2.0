# Network Egress and IP Reputation Architecture

## Product requirement

Proton VPN is the user's preferred upstream/entry tunnel. DroidPy must not silently disconnect it or route around it. When the current Proton VPN exit is unsuitable, DroidPy may recommend or use a separately configured downstream proxy/relay whose connection itself travels through Proton VPN.

DroidPy cannot make a provider-owned Proton VPN exit IP become clean. Reputation is assigned by external sites and reputation providers. The product can measure signals, select a better available egress, and improve request behavior; it cannot guarantee acceptance by every website.

## Traffic model

`Android app -> Proton VPN system tunnel -> optional downstream egress proxy -> destination`

- The Proton VPN Android app remains responsible for the system VPN tunnel.
- A downstream HTTP(S)/SOCKS proxy is an additional hop, not a modification of Proton's server-side exit.
- A downstream proxy must be explicitly configured and tested. Never silently fall back to direct traffic if the proxy fails.
- A second hop can change the destination-visible IP, but it may add latency, reduce reliability, and introduce another party able to observe traffic metadata.
- Android VPN lockdown / always-on settings and provider routing policies may affect whether a downstream connection is possible.

## Egress profiles

Each profile should record:
- display name and type (direct-through-system-VPN, HTTP CONNECT, HTTPS proxy, SOCKS5, or managed relay);
- endpoint and port, authentication reference (never plaintext in logs);
- whether it is intended to be used only while Proton VPN is active;
- browser and Python adapter support;
- last verified exit IP, ASN, country, provider classification, timestamp, and test result.

Credentials must use Android Keystore-backed encrypted storage. Never store credentials, cookies, Authorization headers, or full proxy URLs containing secrets in logs.

## IP health signals

Present evidence, not a false promise of a single definitive cleanliness score:
- observed public exit IP and timestamp;
- country/region, ASN, network operator, and hosting/VPN/proxy classification where available;
- public abuse/reputation feeds, their source and last-updated time;
- DNS resolver and leak checks, clearly distinguishing what the app can and cannot observe;
- latency, connection errors, TLS failures, and per-origin response outcomes;
- whether a site returned 403, 429, CAPTCHA, or another challenge (these are observations, not proof that the IP is dirty).

Reputation results must include source, freshness, confidence, and false-positive caveats. A VPN/datacenter label alone is not a blacklist verdict.

## Safe selection policy

1. Verify Proton VPN is the active system route before testing a Proton-dependent profile.
2. Test candidate egress endpoints through the current system route.
3. Verify the observed destination-facing IP after the candidate hop is active.
4. Prefer the best available combination of reputation evidence, stability, latency, and site compatibility.
5. If a candidate fails, do not silently bypass it or leak traffic directly; report the failure.
6. Avoid rapid IP rotation or identity cycling to defeat site controls. Respect robots.txt, site terms, Retry-After, rate limits, and authentication requirements.
7. If a site blocks or challenges traffic, reduce request rate and request human review where appropriate rather than attempting to evade the control.

## Browser and Python parity

A single profile model is shared, but adapters are explicit:
- Python HTTP libraries need per-library proxy configuration or adapters.
- Android WebView needs its own supported proxy integration and must be verified separately.
- Do not claim that changing one setting transparently routes every socket or every Python package.
- Browser login cookies are shared with Python only through a deliberate, origin-scoped session bridge.

## Delivery phases

1. Define profile model, diagnostics, secret handling, and explicit no-leak fallback behavior.
2. Implement diagnostics for system-VPN observed egress and network health.
3. Add optional downstream proxy profiles and verify the actual exit IP.
4. Add per-library Python adapters and a WebView adapter, each with parity tests.
5. Add a UI for health evidence, candidate comparison, and user-approved switching.

## Non-goals

- No promise to "clean" an IP or bypass a site's access controls.
- No stealth fingerprint spoofing or automated CAPTCHA solving.
- No automatic use of unknown free proxies.
- No hidden traffic routing or silent direct-connection fallback.
