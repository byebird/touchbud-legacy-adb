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

## Source lineage comparison

Compared the original agent version 0.3.74's `LegacyAdb.java` (Git blob `8ea95f74cdc63c5f81a554b340663c5c01ed6407`) against the public source at commit `ac96f52113d168f2ddbc4e0ddbab8ee154459da5` ([LegacyAdb.java](https://github.com/byebird/touchbud-legacy-adb/blob/ac96f52113d168f2ddbc4e0ddbab8ee154459da5/src/main/java/io/touchbud/legacyadb/LegacyAdb.java), blob `723a0026d95389a7ec48f18951d5ef818093b542`).

Method: trim each line, omit blank lines and lines beginning with conventional Java comment markers, and calculate the longest common subsequence of exact remaining lines. This is a textual comparison, not semantic equivalence or a binary match. It finds **302 ordered exact line matches out of 368 original lines and 474 public lines** (82.1% of the original filtered lines). Shared boilerplate and braces count; the metric excludes the separately extracted protocol helper.

| Component | Comparison |
| --- | --- |
| Handshake before banner parsing | Identical after the stated line normalization, including CNXN, optional AUTH signature/public-key exchange, and refusal handling |
| Missing-feature parsing | Same algorithm, extracted into LegacyProtocol with minor syntax changes |
| Classic shell | Identical service selection and `shell:` opening statements; output normalization extracted into a helper |
| Negotiated payload | Same peer-provided value, with additional bounds validation in the public version |
| Paced transfer | Shared write/ACK mechanism, refactored into PacedSender with explicit failure handling and small-payload selection |
| Diagnostic | Identical protocol/payload/features format string |
| Extra public functionality | Operation deadlines, cancellation, device information, SHA-256 verified uploads |

**Conclusion:** the public code is demonstrably derived from the field-tested adapter, but the Git blobs are different and the implementations are not byte-for-byte identical. The successful production probe supports the common handshake and classic-shell design, not an independent hardware pass for the entire public artifact.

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
