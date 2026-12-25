# Legacy ADB hardware qualification

UTC: 2026-12-25T18:21:29.084845700Z
Source commit: f2a1fb7d25eb421fb731ac90ff69a845f048f4cb
Transport: direct TCP using LegacyAdb (not adb CLI)
Transfer deadline per operation: 10 minutes (verified push includes streamed readback; independent pull separate)
Outgoing legacy frame limit for all transfer phases: 1024 bytes; incoming DATA sizes are daemon-controlled

| Test | Status | Duration | Detail |
| --- | --- | --- | --- |
| Handshake, authorized connection, device identity | PASS | 193 ms |  |
| Classic or v2 shell output | PASS | 62 ms |  |
| Verified push / independent pull / SHA-256 / cleanup (1 MiB) | PASS | 14815 ms |  |
| Verified push / independent pull / SHA-256 / cleanup (10 MiB) | PASS | 133151 ms |  |
| Verified push / independent pull / SHA-256 / cleanup (50 MiB) | PASS | 603763 ms |  |
| Sleep command preflight | PASS | 1062 ms |  |
| Operation timeout closes transport | PASS | 336 ms |  |
| Reconnect after timeout | PASS | 67 ms |  |
| Cancellation preserves interrupt flag | PASS | 183 ms |  |
| Reconnect after cancellation | PASS | 53 ms |  |
| Sequential shell stress (100 commands) | PASS | 8826 ms |  |

Manufacturer: Allwinner
Model: YF_XXXG
Android: 6.0.1
SDK: 23
ABI: arm64-v8a
Link: link? protocol 0x01000000? max payload 4096 bytes? features none announced? paced push? framed SYNC v1
Result: PASS (11 passed, 0 failed; dependent tests omitted after preflight or transfer failure)
