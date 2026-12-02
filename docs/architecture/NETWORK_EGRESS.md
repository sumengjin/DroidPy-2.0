# Network Entry, Routing, Egress and IP Reputation

## Product requirement

DroidPy is entry-provider agnostic. Possible entry paths include:
- ordinary Wi-Fi or mobile data;
- a system VPN such as Proton VPN or another provider;
- a user-configured upstream proxy or gateway;
- an explicitly configured managed relay.

The user may keep an existing system VPN as the entry tunnel and optionally route DroidPy traffic through a second, downstream proxy/relay. Proton VPN is an example, not a hard-coded dependency.

## Traffic model

`Android network (Wi-Fi/mobile) -> optional system VPN entry -> optional DroidPy downstream proxy/relay -> destination`

The actual path depends on Android's active VPN, per-app routing, provider policy, and the selected proxy. DroidPy must inspect and verify the observed path rather than assume that every connection follows the same route.

- Do not attempt to take over or silently disconnect another VPN provider.
- Android normally allows one active system VPN service per user/profile. DroidPy should use the existing system VPN as transport and add an app-level proxy hop where compatible, not attempt to run a competing VPN service.
- A downstream proxy is a distinct hop, not a way to rewrite the upstream VPN provider's exit IP.
- A downstream connection must itself travel through the selected entry path. Verify this with destination-visible IP checks.
- Never silently fall back to a direct route when a required proxy fails. Fail closed and explain the failure.
- A second hop can improve destination-facing IP choice but adds latency, cost, trust and failure points.

## Entry and egress profiles

An entry profile describes the observed/selected base transport (system default, Wi-Fi, cellular, or externally managed VPN). DroidPy does not store another VPN provider's private credentials or claim control over its server selection.

An egress profile records:
- display name and type (system route, HTTP CONNECT, HTTPS proxy, SOCKS5, or managed relay);
- endpoint and port, credential reference (never plaintext in logs);
- optional requirement that a named entry transport/VPN be active;
- browser and Python adapter support;
- last verified destination-visible IP, ASN, country, provider classification, timestamp, and test result.

Credentials must use Android Keystore-backed encrypted storage. Never store credentials, cookies, Authorization headers, or full proxy URLs containing secrets in logs. Do not automatically select unknown free proxies.

## IP health signals

Present evidence, not a false promise of a single definitive cleanliness score:
- observed public exit IP and timestamp;
- available country/region, ASN, network operator, and hosting/VPN/proxy classification;
- public abuse/reputation feeds, their source and last-updated time;
- DNS resolver and leak checks, clearly distinguishing what the app can and cannot observe;
- latency, connection errors, TLS failures, and per-origin response outcomes;
- whether a site returned 403, 429, CAPTCHA, or another challenge (observations, not proof that an IP is dirty).

Reputation results must include source, freshness, confidence, and false-positive caveats. A VPN/datacenter label alone is not a blacklist verdict. A provider-owned exit IP cannot be made intrinsically clean by a client app; DroidPy can measure it, choose another available route, or use an explicitly configured downstream egress.

## Safe selection policy

1. Detect the current base transport and whether a system VPN is active.
2. Test the selected egress using the same routing path the browser/Python adapter will use.
3. Verify the destination-visible IP after the egress is active.
4. Prefer the best available combination of reputation evidence, stability, latency, and legitimate site compatibility.
5. If a candidate fails, do not silently bypass it or leak traffic directly; report the failure.
6. Avoid rapid IP rotation or identity cycling to defeat site controls. Respect robots.txt, site terms, Retry-After, rate limits, and authentication requirements.
7. If a site blocks or challenges traffic, reduce request rate and request human review where appropriate rather than attempting to evade the control.

## Browser and Python parity

A shared profile model does not imply all Android and Python sockets share a proxy automatically:
- Python HTTP libraries need per-library proxy configuration or adapters.
- Android WebView needs its own supported proxy integration and must be verified separately.
- Native libraries and packages may ignore app-level proxy settings; report unsupported adapters rather than claiming full coverage.
- Browser login cookies are shared with Python only through a deliberate, origin-scoped session bridge.

## Delivery phases

1. Define profile model, diagnostics, secret handling, and explicit no-leak fallback behavior.
2. Implement diagnostics for active transport and observed system-route egress.
3. Add optional downstream proxy profiles and verify actual destination-visible IP.
4. Add per-library Python adapters and a WebView adapter, each with parity tests.
5. Add reputation sources, UI comparison, and user-approved switching.

## Non-goals

- No promise to "clean" an IP or bypass a site's access controls.
- No stealth fingerprint spoofing or automated CAPTCHA solving.
- No automatic use of unknown free proxies.
- No hidden traffic routing or silent direct-connection fallback.
