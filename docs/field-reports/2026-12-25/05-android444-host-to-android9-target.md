# Legacy ADB hardware qualification — Android host
UTC: 20261225T192305839Z
Source commit: f2a1fb7d25eb421fb731ac90ff69a845f048f4cb
Host Android: 4.4.4 / API 19
Transport: direct TCP using shared public LegacyAdb
Requested transfers: [1, 10, 50] MiB; 100 sequential commands
Legacy SYNC maximum frame: 1024 bytes including header; stop after first transfer failure.

| Test | Status | Duration | Detail |
| --- | --- | --- | --- |
| Handshake, authorized connection, device identity | PASS | 13641 ms |  |
| Classic or v2 shell output | PASS | 309 ms |  |
Diagnostic: selected legacy frame limit 1024 bytes including header.
| Verified push / independent pull / SHA-256 / cleanup (1 MiB) | PASS | 9821 ms |  |
| Verified push / independent pull / SHA-256 / cleanup (10 MiB) | PASS | 77269 ms |  |
| Verified push / independent pull / SHA-256 / cleanup (50 MiB) | PASS | 419478 ms |  |
| Sleep command preflight | PASS | 1216 ms |  |
| Operation timeout closes transport | PASS | 401 ms |  |
| Reconnect after timeout | PASS | 260 ms |  |
| Cancellation preserves interrupt flag | PASS | 247 ms |  |
| Reconnect after cancellation | PASS | 214 ms |  |
| Sequential shell stress (100 commands) | PASS | 6168 ms |  |

Manufacturer: Amlogic
Model: HK1 BOX S905X3
Android: 9
SDK: 28
ABI: armeabi-v7a
Link: link? protocol 0x01000001? max payload 1048576 bytes? features ?stat_v2? cmd? shell_v2?
Result: PASS (11 passed, 0 failed; dependent tests may be skipped after preflight or transfer failure)
