# Physical qualification reports — 25 December 2026

Unedited runner reports for release candidate `f2a1fb7` (1.0.0 RC1). Only the file names were changed. The runners leave out addresses, keys and serial numbers. In the `Link:` lines, the separators were lost to a code-page conversion (`?` stands for `:` or `,`). The summary and interpretation are in [FIELD_TESTS.md](../../../FIELD_TESTS.md#physical-qualification-of-the-exact-release-candidate--25-december-2026).

| File | Host | Target | Result |
| --- | --- | --- | --- |
| [01](01-desktop-host-to-android6-target.md) | Windows, Java 17, desktop runner | Allwinner, Android 6.0.1 / API 23, legacy daemon | 11/11 PASS (1/10/50 MiB) |
| [02](02-forced-disconnect-android6-target.md) | Windows, Java 17, relay between library and device | Same Android 6.0.1 device | 2/2 PASS (DROP, STALL) |
| [03](03-android6-host-loopback-standard.md) | Android tester on Android 6.0.1 / API 23 | Its own daemon, loopback | 10/10 PASS |
| [04](04-android6-host-loopback-50mib.md) | Android tester on Android 6.0.1 / API 23 | Its own daemon, loopback | 11/11 PASS (1/10/50 MiB) |
| [05](05-android444-host-to-android9-target.md) | Android tester on Rockchip RK3188, Android 4.4.4 / API 19 | Amlogic S905X3, Android 9, LAN | 11/11 PASS (1/10/50 MiB) |
| [06](06-android444-host-selftests-busy-daemon.md) | Android tester on the same Android 4.4.4 device | Its own daemon, loopback and LAN address | Handshake timeout. Another ADB session already held that daemon's only connection. |

Desktop runs used `HardwareQualification` and `LocalAdbKeyLoader` compiled from a clean `f2a1fb7` checkout (dadb 1.2.7, Okio 3.6.0). Android runs used this repository's CI artifact `legacy-adb-android-tester` from run 48993425651 (tag `v1.0.0-rc.1`, APK SHA-256 `999ad62957bac09f2fe7920412c3ccb63c6ea6d6e6bf04c450711d1a68b69726`). The relay used for report 02 is not yet part of this repository.
