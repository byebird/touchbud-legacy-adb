# Forced transfer disconnect

UTC: 2026-12-25T18:37:43.563392500Z
Source commit: f2a1fb7d25eb421fb731ac90ff69a845f048f4cb
Transport: direct TCP using LegacyAdb through a local relay that resets (DROP) or blackholes (STALL) both sockets

| Test | Status | Detail |
| --- | --- | --- |
| Forced DROP mid-transfer (10 MiB, trigger ~2 MiB, deadline PT5M) | PASS | IOException 28 ms after the DROP (total 17007 ms); partial file /data/local/tmp/legacy-fd-drop-0fcb293f-75ca-4054-9801-abb550450820.bin: No such file or directory; no growth after 5 s: true; removed: true; verified 1 MiB push after the DROP: SHA-256 match |
| Forced STALL mid-transfer (10 MiB, trigger ~2 MiB, deadline PT45S) | PASS | SocketTimeoutException 26498 ms after the STALL (total 45085 ms); partial file /data/local/tmp/legacy-fd-stall-0f2f3b43-63ba-46fd-9450-f3514cea69a7.bin: No such file or directory; no growth after 5 s: true; removed: true; verified 1 MiB push after the STALL: SHA-256 match |

Result: PASS (2 passed, 0 failed)
