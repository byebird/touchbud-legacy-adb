# Legacy ADB hardware qualification — Android host
UTC: 20261225T184114993Z
Source commit: f2a1fb7d25eb421fb731ac90ff69a845f048f4cb
Host Android: 6.0.1 / API 23
Transport: direct TCP using shared public LegacyAdb
Requested transfers: [1, 10] MiB; 100 sequential commands
Legacy SYNC maximum frame: 1024 bytes including header; stop after first transfer failure.

| Test | Status | Duration | Detail |
| --- | --- | --- | --- |
| Handshake, authorized connection, device identity | PASS | 131 ms |  |
| Classic or v2 shell output | PASS | 65 ms |  |
Diagnostic: selected legacy frame limit 1024 bytes including header.
| Verified push / independent pull / SHA-256 / cleanup (1 MiB) | PASS | 3336 ms |  |
| Verified push / independent pull / SHA-256 / cleanup (10 MiB) | PASS | 24210 ms |  |
| Sleep command preflight | PASS | 1046 ms |  |
| Operation timeout closes transport | PASS | 315 ms |  |
| Reconnect after timeout | PASS | 60 ms |  |
| Cancellation preserves interrupt flag | PASS | 175 ms |  |
| Reconnect after cancellation | PASS | 76 ms |  |
Diagnostic: transient connection timeout; one retry (no key offer).
| Sequential shell stress (100 commands) | PASS | 21102 ms |  |

Manufacturer: Allwinner
Model: YF_XXXG
Android: 6.0.1
SDK: 23
ABI: arm64-v8a
Link: link? protocol 0x01000000? max payload 4096 bytes? features none announced? paced push? framed SYNC v1
Result: PASS (10 passed, 0 failed; dependent tests may be skipped after preflight or transfer failure)
