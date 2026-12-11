# Hardware field evidence

This document distinguishes measurements of the original embedded adapter from tests of this extracted Java library. The original implementation has been used on physical devices; the public snapshot is a separate, evolved implementation and still requires its own hardware qualification.

## 2026-12-11 — classic ADB probe, original embedded adapter

| Item | Observed |
| --- | --- |
| Target | Rockchip RK3188, Android 4.4.4 (API 19, inventory-reported OS) |
| Transport | Authorized ADB over TCP on a private LAN |
| Client application | Android device-management agent, reported version 0.3.74 |
| Operation | Read-only neighbour probe |
| Protocol | 0x01000000 |
| Negotiated maximum payload | 4096 bytes |
| Advertised features | None |
| Paced push availability | Reported available |
| Model query | `rk3188` |
| Probe completion | `(ok)` |

Redacted transcript excerpt (operator-provided screenshot):

```text
link: protocol 0x01000000, max payload 4096 bytes, features none announced, paced push
$ getprop ro.product.model
rk3188
...
(ok)
```

The versioned original source was reviewed: its probe creates the connection through LegacyAdb, emits the matching link diagnostic, and queries the model using the classic shell fallback when shell v2 is absent. Its dependency pins are dadb 1.2.7 and Okio 3.6.0, matching this library. This is strong source/log evidence for the original adapter, not an APK binary attestation. The screenshot does not independently establish the identity of the source device or which authorization mechanism was used.

**Passed:** connection and feature negotiation, classic shell model query, probe completion on the legacy target. **Not exercised:** actual paced file transfer (the log only reports availability), checksum verification, cancellation, timeout recovery, authentication refusal, or modern-target regression. The probe did not change device settings or install software.

## Historical production evidence — 2026-09-23

Original project documentation records a successful transfer of a 3,525,177-byte APK to an RK3188 Android 4.4.4 device, a matching byte count, successful installation, and an updated helper reporting back automatically. These are historical documented results, not a new independent measurement or cryptographic read-back verification.

## Qualification of the extracted public snapshot

The public implementation retains the core compatibility mechanisms but extends them, including small-payload pacing selection, explicit operation deadlines and cancellation, and SHA-256 read-back verification. The December probe and historical measurements must not be represented as execution of the extracted artifact.

| Public snapshot test | Status |
| --- | --- |
| Maven build, dadb ABI and loopback tests | Verified in CI |
| Dependency-free protocol regression tests | Verified (10 checks) |
| Physical-device execution of the extracted artifact | Pending |
| Verified file transfer on physical hardware | Pending |
| Legacy and modern target regression matrix | Pending |

See [RELEASE_CHECKLIST.md](RELEASE_CHECKLIST.md) for remaining gates. Public reports omit customer identifiers, network addresses, device IDs, credentials and private repository links.
