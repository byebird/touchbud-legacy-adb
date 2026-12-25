# Legacy ADB hardware qualification — Android host
UTC: 20261225T184249085Z
Source commit: f2a1fb7d25eb421fb731ac90ff69a845f048f4cb
Host Android: 6.0.1 / API 23
Transport: direct TCP using shared public LegacyAdb
Requested transfers: [1, 10, 50] MiB; 100 sequential commands
Legacy SYNC maximum frame: 1024 bytes including header; stop after first transfer failure.

| Test | Status | Duration | Detail |
| --- | --- | --- | --- |
| Handshake, authorized connection, device identity | PASS | 130 ms |  |
| Classic or v2 shell output | PASS | 48 ms |  |
Diagnostic: selected legacy frame limit 1024 bytes including header.
| Verified push / independent pull / SHA-256 / cleanup (1 MiB) | PASS | 3378 ms |  |
| Verified push / independent pull / SHA-256 / cleanup (10 MiB) | PASS | 24067 ms |  |
| Verified push / independent pull / SHA-256 / cleanup (50 MiB) | PASS | 115446 ms |  |
| Sleep command preflight | PASS | 1050 ms |  |
Diagnostic: transient connection timeout; one retry (no key offer).
| Operation timeout closes transport | PASS | 15317 ms |  |
| Reconnect after timeout | PASS | 113 ms |  |
Diagnostic: transient connection timeout; one retry (no key offer).
| Cancellation preserves interrupt flag | PASS | 15187 ms |  |
| Reconnect after cancellation | PASS | 111 ms |  |
Diagnostic: transient connection timeout; one retry (no key offer).
| Sequential shell stress (100 commands) | PASS | 21149 ms |  |

Manufacturer: Allwinner
Model: YF_XXXG
Android: 6.0.1
SDK: 23
ABI: arm64-v8a
Link: link? protocol 0x01000000? max payload 4096 bytes? features none announced? paced push? framed SYNC v1
Result: PASS (11 passed, 0 failed; dependent tests may be skipped after preflight or transfer failure)
