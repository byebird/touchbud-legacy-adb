# Legacy ADB for Java

**English · [Deutsch](README.de.md) · [Magyar](README.hu.md)**

[![Android 4.4.4 hardware qualification: nine selected tests passed](docs/kitkat-hardware-en.svg)](docs/kitkat-hardware-en.svg)

**[🧸 Explain it like I'm five — The little robot translator / Der kleine Roboter-Übersetzer / A kis robottolmács](docs/ELI5.md)**

A vendor-independent Java compatibility adapter for authorized ADB-over-TCP connections. It is intended for phones, tablets, TV boxes and embedded Android devices that expose compatible ADB services. Java applications can use it without running a local ADB server or replacing the device operating system.

## The story behind the project — giving old technology a second life

Over the years, I have seen displays, smartphones, tablets and Android-powered kiosks gathering dust in garages and storage rooms. Whenever I switched them on, I was surprised by how well they still worked: the screens, touchscreens and even the cameras were still functional.

Their problem? They were running Android 4, 5 or 6. The software world had moved on. On many devices Google Play was no longer usable — but did a screen that simply displayed posters or played videos really need it?

Why throw away something that still works?

That question inspired **Touchbud Legacy ADB**: a bridge between yesterday's devices and today's software. Where the hardware remains suitable and can be operated safely, we want to give it another useful life instead of replacing it.

**Less electronic waste. Less unnecessary spending. More possibilities.**

Older operating systems still have security limitations; this adapter does not provide OS security updates. Reuse responsibly on trusted, appropriately restricted networks.

— Balázs Szaradics, founder of Touchbud

## Where this project comes from

[Touchbud](https://touchbud.com) develops modular digital signage and interactive information systems: from remotely managed posters and videos to digital menus, product catalogues, wayfinding and touchscreen information points. Our work also involves remote device management, maintenance and reliable content delivery in real-world installations.

Working with existing displays from different manufacturers and generations is a natural part of that work. Legacy ADB grew out of the technical challenges we encountered there. We want to make useful, compatible hardware last longer where it can be operated safely, rather than make replacement the default.

This open-source library is a separate, vendor-independent contribution. It does not require a Touchbud subscription or account. Since December 2026 the RemoteDroid device-management agent (0.3.84 and later) uses the 1.0.0 RC1 sources for its ADB connections and verified pushes; the resumable-transfer parts are not used there yet. See [field evidence](FIELD_TESTS.md#exact-release-candidate-f2a1fb7-in-a-production-device-management-agent--2425-december-2026).

Project background: [touchbud.com](https://touchbud.com).

**Status:** 1.0.0 RC1 (release candidate; not yet a stable release). The implementation is derived from a field-tested adapter in a maintained device-management application. The extracted public snapshot passed all 11 opt-in physical hardware checks on an Amazon Fire TV Stick 4K Plus (Android 13), including verified 1, 10 and 50 MiB transfers, deadlines, cancellation and reconnection. It is not yet a qualified legacy-device release. GitHub Actions has verified the Maven build on Java 17, including the dadb ABI and loopback tests, and all ten dependency-free protocol regression checks. Independent legacy-device hardware qualification remains a release gate.

**Physical qualification of the exact release candidate (25 December 2026):** the RC1 sources passed the full suite against an Android 6.0.1 legacy daemon (11/11, verified 1/10/50 MiB), as an Android 6 host (11/11) and as an Android 4.4.4 / API 19 host (11/11). Forced connection drops and stalls failed cleanly with no partial file and no replayed writes. Unanswered, refused and approved authorization prompts behaved as expected, and verified pushes of up to 19.8 MB reached a KitKat target. Still open: 50 MiB to a KitKat target, a forced disconnect on KitKat hardware, and more modern vendors. See [field evidence](FIELD_TESTS.md#physical-qualification-of-the-exact-release-candidate--25-december-2026) and the [release checklist](RELEASE_CHECKLIST.md).

**Experimental hardware milestone (11 December 2026):** the updated desktop Java adapter passed [9/9 selected physical checks against Android 4.4.4 / RK3188](https://github.com/byebird/touchbud-legacy-adb/blob/experiment/android6-framed-sync/FIELD_TESTS.md#physical-android-444-target-qualification--2026-12-11), including verified 1 and 10 MiB native transfers in separate runs, timeout, cancellation and reconnection. The 10 MiB check completed in 725.385 s with a 4096-byte outgoing profile; all 27 automated tests passed on that experimental source. Android 6.0.1 loopback passed 11/11 on the checksum-corrected experimental tester; Android 13 passed 11/11 on an earlier public build. The 50 MiB KitKat run was blocked before transfer by network reachability; standalone API 19 host authorization and modern regression on the exact candidate remain open. No stable release or preview APK was replaced.

## Emulator qualification — 12 December 2026

The candidate [`1cc4560`](https://github.com/byebird/touchbud-legacy-adb/commit/1cc45603fb7bb33d19bfce010ad4e7fe9888324f) completed [CI run #13](https://github.com/byebird/touchbud-legacy-adb/actions/runs/48949552868): **21/21 available native ADB target profiles passed** (API 15–19 and 21–36), including verified 1/10/50 MiB transfers, deadlines, cancellation and reconnection. **17/17 APK builds and local simulated resume tests passed** (API 19 and 21–36). API 22 passed on retry after a Maven Central HTTP 429; API 14, 20 and 37 had no suitable emulator image. Windows/Linux verification and the Android APK build passed. The host APK supports API 19 and later; API 15–18 were tested as targets only. These are emulator results, not full physical-device certification. Real network-disconnect resume, exact-candidate physical regression and the remaining [release gates](RELEASE_CHECKLIST.md) are open.

The 1.0.0 RC1 source uses the integrated emulator-qualified implementation; a new versioned APK must be built and verified before publication. See [RC1 release notes](docs/RELEASE_1.0.0_RC1.md).

## Quick start and hardware evidence

**[Download the earlier Android tester preview (0.1.0)](https://github.com/byebird/touchbud-legacy-adb/releases/tag/android-tester-v0.1.0-preview)** · [Detailed field tests](FIELD_TESTS.md) · [Release checklist](RELEASE_CHECKLIST.md)

| Download | Minimum host OS | Qualification status |
| --- | --- | --- |
| [Android tester APK](https://github.com/byebird/touchbud-legacy-adb/releases/download/android-tester-v0.1.0-preview/LegacyAdbTester-debug.apk) | Android 6.0 / API 23 | Build verified; Android 6 hardware runtime pending |
| [Experimental KitKat tester APK](https://github.com/byebird/touchbud-legacy-adb/releases/download/android-tester-v0.1.0-preview/LegacyAdbTester-KitKat-debug.apk) | Android 4.4 / API 19 | Physical installation, Dalvik startup and authentication preflight verified; full qualification pending |
| [SHA256SUMS.txt](https://github.com/byebird/touchbud-legacy-adb/releases/download/android-tester-v0.1.0-preview/SHA256SUMS.txt) | — | Verify the downloaded APK before installing |

These are debug-signed qualification previews, not production management agents. Use only explicitly authorized test devices.

### Physical hardware results — 11 December 2026

| Client / target | Evidence | Status |
| --- | --- | --- |
| Windows / Java 17 → RK3188 Android 4.4.4 (experimental branch) | Verified 1 and 10 MiB transfers (separate 9/9 runs), timeout, cancellation, recovery, 20 sequential shell commands | **9/9 selected checks PASS** |
| Windows 11 / Java 17 → Fire TV Stick 4K Plus, Android 13 | Public Java adapter, 11/11 checks: verified 1/10/50 MiB transfers, shell, timeout, cancellation, reconnection | PASS |
| Android 9 management agent → RK3188, Android 4.4.4 | Original embedded adapter, classic shell, 4 KiB payload, 3,525,228-byte native paced PUSH, new connection after transfer | PASS for measured operations; PUSH source checksum unavailable |
| Android 4.4.4 RK3188 → local ADB daemon | Public experimental APK installed, started on Dalvik, generated a qualification report and reached RSA authorization | Partial: key not authorized; remaining tests not run |
| Allwinner Android 6.0.1 / API 23 host and loopback target | Experimental checksum-corrected tester: 1/10/50 MiB, 100 sequential shell commands | **11/11 PASS**; published preview APK predates fix |

The original embedded adapter and extracted public Java library share implementation lineage but are not identical binaries. Local disk copy tests and HTTP delivery are not native ADB sync qualification. See [FIELD_TESTS.md](FIELD_TESTS.md) for precise evidence and limitations.

### Latest experimental transfer measurements

| Target / profile | Verified transfer check | Duration |
| --- | --- | ---: |
| Android 4.4.4 / 1024 bytes | 1 MiB | 129.297 s |
| Android 4.4.4 / 4096 bytes | 1 MiB | 78.082 s |
| Android 4.4.4 / 4096 bytes | 10 MiB | 725.385 s |

The 1 MiB check was 39.6% shorter in the second run, not a controlled benchmark. Each check includes PUSH, streamed SHA-256 verification, independent PULL and cleanup. The 10 MiB run recorded 241.859 s PUSH, 232.971 s verification and 249.113 s independent PULL. Live byte counts, percentage and throughput now work on the experimental branch. The selected frame limit controls outgoing frames; incoming DATA sizes are daemon-controlled.

The previous published preview binaries predate the emulator-qualified candidate. See the [complete experimental field notes](https://github.com/byebird/touchbud-legacy-adb/blob/experiment/android6-framed-sync/FIELD_TESTS.md).

## What it fixes

| Compatibility issue | Adapter behavior |
| --- | --- |
| Early daemons omit the `features=` field in the connection banner | Accepts the connection and treats feature negotiation as absent. |
| Devices without `shell_v2` do not recognize the newer shell service | Uses the classic `shell:` request for single commands. |
| Early daemons advertise a small maximum payload (often 4 KiB) | Waits for each file-transfer acknowledgement, even when the daemon advertises optional features. |
| Classic SYNC frame boundaries and partial-buffer checksums | Framed SYNC v1 sends complete bounded records and passes exact-length arrays to the pinned dadb writer for checksum-required peers. |
| A sync stream closes or refuses an acknowledgement | Aborts the transfer instead of continuing to send data. |
| Local file handles remain open after dadb File-based transfers | Closes owned file sources and sinks explicitly on both legacy and modern paths. |
| An incompatible dadb version lacks required internal symbols | Rejects legacy file transfers explicitly instead of silently disabling pacing. |

The upstream [dadb](https://github.com/mobile-dev-inc/dadb) library supplies the ADB transport and most operations. We pin `dev.mobile:dadb:1.2.7` because the adapter depends on specific internal ABI symbols. Whether later versions need these workarounds must be independently retested; the adapter makes no claim about current upstream releases.

## Build and test

Requirements: a JDK 17+ and Maven 3.9+ (with access to Maven Central).

```sh
mvn verify
mvn install
```

The dependency-free tests can also run without Maven:

```sh
sh scripts/test-core.sh
```

For another Maven project, add the release candidate from Maven Central:

```xml
<dependency>
  <groupId>io.github.byebird</groupId>
  <artifactId>legacy-adb</artifactId>
  <version>1.0.0-rc.1</version>
</dependency>
```

1.0.0-rc.1 has been on [Maven Central](https://central.sonatype.com/artifact/io.github.byebird/legacy-adb) since 25 December 2026, with signed sources and Javadoc. It is a release candidate, not a stable release: see the [release checklist](RELEASE_CHECKLIST.md). A local `mvn install` builds the same coordinates.

## Use

The target device must be yours or one you are explicitly authorized to administer, with ADB-over-TCP enabled and reachable on a trusted network. Use an existing ADB key pair and approve the device's debugging authorization prompt when required. Never expose an ADB TCP port directly to the public internet.

```java
import dadb.AdbKeyPair;
import dadb.Dadb;
import io.touchbud.legacyadb.LegacyAdb;

import java.io.File;

class Example {
    static void run(String host, int port, AdbKeyPair key) throws Exception {
        try (Dadb adb = LegacyAdb.create(host, port, key)) {
            var result = LegacyAdb.shellResult(adb, "getprop ro.build.version.release");
            System.out.println(result.output());
            // Use an explicitly authorized test device and a controlled file.
            adb.push(new File("hello.txt"), "/data/local/tmp/legacy-adb-test.txt", 0644,
                     System.currentTimeMillis());
        }
    }
}
```

For a silent trust check, use the overload with `offerPublicKey = false`; an untrusted key causes an authorization error instead of prompting. This adapter never bypasses device authorization.

### Operation timeout and cancellation

Use the timed API around a complete operation after connecting:

```java
try (Dadb adb = LegacyAdb.create(host, port, key)) {
    var response = LegacyAdb.runWithTimeout(adb, java.time.Duration.ofSeconds(10),
            connection -> LegacyAdb.shellResult(connection, "getprop ro.build.version.release"));
    System.out.println(response.output());
}
```

The callback runs on a worker thread. Use the same pattern for a file transfer,
returning `null` after the transfer. Consume and close any streams within the
callback. Use the connection exclusively until the callback result is returned.

Interrupt the thread waiting in `runWithTimeout` to cancel the operation. For
example, call `cancel(true)` on the future for the task that calls it. This
preserves the waiting thread's interrupt flag and raises
`InterruptedIOException`. A deadline raises `SocketTimeoutException`. Both
abort an in-flight operation by closing the TCP connection. Open a new
connection for subsequent work, and check the remote result before retrying
writes. Local I/O supplied by a callback must cooperate with interruption.

### Device information and verified uploads

```java
try (Dadb adb = LegacyAdb.create(host, port, key)) {
    var info = LegacyAdb.deviceInfo(adb, java.time.Duration.ofSeconds(5));
    System.out.println(info.model() + " / Android " + info.release());

    String sha256 = LegacyAdb.pushVerified(adb, java.time.Duration.ofSeconds(30),
            new File("hello.txt"), "/data/local/tmp/legacy-adb-test.txt", 0644,
            System.currentTimeMillis());
    System.out.println(sha256);
}
```

`deviceInfo` returns the manufacturer, model, Android release, optional SDK
level and ABI reported by `getprop`. Older firmware can omit fields. The
adapter does not collect the serial number in this result.

`pushVerified` verifies the transferred bytes by reading them back over ADB
and comparing both SHA-256 digests. The same deadline covers both directions.
The read-back is streamed and requires read access to the remote file. Reserve
time for the additional transfer. Use printable ASCII for the remote path
because the pinned dadb version sends path lengths as character counts.
An interrupted or failed verification can leave the destination changed.

## Compatibility and limitations

- **Client**: Java/JVM 17; Android integration requires a compatible build toolchain and support for dadb's Java library APIs. For Android host versions lacking `java.util.Base64`, configure core-library desugaring and test the actual runtime; the host and target requirements are distinct.
- **Target**: Android devices that expose authorized classic TCP ADB. Capability depends on the daemon and firmware. A USB-only device, a device that exposes only wireless pairing, or a recovery build that exposes only sideload requires a different transport or service.
- **Shell results:** prefer `LegacyAdb.shellResult()`. Its exit code is empty for classic shell, whose output may include stderr. Shell v2 returns separate output and an exit code from 0 to 255. Interactive `openShell()` requires shell v2. The inherited `Dadb.shell()` API retains its synthetic zero for classic-shell compatibility.
- **Transfers:** use the public `push()` methods for the paced legacy path. Legacy `push()` and `pull()` use framed SYNC v1. Raw streams and direct `openSync()` are not paced by this adapter. Other dadb methods are delegated; they are not all guaranteed on legacy targets.
- **Operations:** the initial socket connection and authorization have deadlines. Operations on an established connection have a deadline when run through `runWithTimeout`.
- **One connection at a time on some old daemons:** a tested Android 4.4.4 daemon served only one TCP connection at a time. While one connection was open, or waiting for key authorization, new connections were accepted but never answered, and timed out after 15 s. Close connections promptly and do not run two ADB clients against such a device at once.
- **Authorization outcome:** a refused prompt and an unanswered prompt look the same to the client, because adbd sends nothing on refusal. Both end in `AdbUnauthorizedException` when the device's authorization window (about 60 s) closes.
- This is not a wireless-debugging pairing client, device-discovery scanner, security bypass, firmware flasher or remote-control server. It does not enable TCP ADB, acquire credentials or grant permissions.
- Because the adapter uses internal dadb ABI symbols, the pinned version and ABI regression test are part of its compatibility contract.

## Tests

`scripts/test-core.sh` exercises feature parsing, classic shell output, packet size validation, exact packet contents, acknowledgement failure and transport failure. `mvn verify` adds a dadb ABI compatibility test and loopback fixtures for handshake, classic shell, a stalled shell deadline, cancellation during a file transfer, device information and SHA-256 read-back verification.

Before publishing a release, verify on authorized devices from multiple vendors, starting with Android 4.4, Android 6 and a modern Android version. Record the firmware, transport and individual operations that passed. See [RELEASE_CHECKLIST.md](RELEASE_CHECKLIST.md).

## Opt-in physical-device qualification (Windows)

The [hardware runner](src/test/java/io/touchbud/legacyadb/HardwareQualification.java) and [PowerShell launcher](scripts/hardware-test.ps1) build the exact clean Git checkout, run the ordinary Maven tests, and exercise the public Java adapter directly over authorized TCP ADB. Ordinary CI never connects to hardware.

From a clean checkout in PowerShell, use the device's actual `ro.product.model` value and its authorized private LAN address (replace the examples):

```powershell
.\scripts\hardware-test.ps1 -TargetHost 192.168.1.100 -ExpectedModel 'ACTUAL_MODEL' -GenerateKey -AllowKeyOffer
```

If exactly one already-authorized IPv4 TCP device is listed by `adb devices`, omit `-TargetHost` to select it. No network scanning or automatic ADB enabling is performed. The expected model is checked before any file transfer. Use `-KeyDirectory` for an existing compatible dadb key pair; the default dedicated key directory is outside the repository. `-GenerateKey` creates a pair only when neither key file exists. `-AllowKeyOffer` explicitly permits the standard authorization prompt, which must be approved on the device when necessary. Subsequent runs with a trusted key need neither flag.

The optional `-InstallPrerequisites` flag attempts to install missing Git, JDK and Maven packages through WinGet; if a package is unavailable or installation requires approval, follow the installer or install the tool from its official source. Alternatively install Git, JDK 17+ and Maven 3.9+ beforehand. A standalone downloaded copy of the launcher supports `-Clone` to clone the public main branch into a new workspace.

The runner checks the handshake, identity, shell output, verified push and independent read-back of 1, 10 and 50 MiB test files, SHA-256, timeout, cancellation, reconnection and 100 sequential shell commands. Use `-SizesMiB 1,10` or `-Iterations 20` to shorten the run. Only unique temporary files under `/data/local/tmp` are written; cleanup is attempted even after failure. No APK is installed or firmware changed. Run on a test device with adequate free space, not a production display. If the connection drops during cleanup, inspect and remove only the test's own leftover files.

The local `target/hardware-report-*.md` records the source commit, hardware metadata and individual PASS/FAIL results. Review before sharing; nothing is automatically uploaded. The recorded Android 13 pass is available in [FIELD_TESTS.md](FIELD_TESTS.md#2026-12-11--public-artifact-on-physical-android-13). A modern device pass does not replace tests against legacy targets.

## Android hardware tester (API 19+)

The [Android tester](android-tester/README.md) compiles the same public adapter source files into a separate APK, with an explicit target, opt-in ADB key offer, fixed qualification checks and local report export. It can test an authorized local daemon via loopback or another private-LAN device. Download the [versioned preview and checksums](https://github.com/byebird/touchbud-legacy-adb/releases/tag/android-tester-v0.1.0-preview), or build through the [Android tester APK workflow](https://github.com/byebird/touchbud-legacy-adb/actions/workflows/android-tester.yml). The integrated candidate supports API 19+; the previous published preview has separate APKs. The corrected experimental API 23 tester passed 11/11 physical loopback checks; the published preview APK predates those fixes.

## Upstream

The preferred long-term outcome is to contribute generally useful, tested fixes to dadb itself. This adapter is intentionally small. Bug reports and improvements that apply to other implementations are welcome; never include private device keys, network addresses, customer data or logs containing credentials.

## Project and attribution

**Project founder and maintainer:** [Balázs Szaradics MSc. (byebird)](https://github.com/byebird)  
**Project:** Touchbud / Feedex Ltd. (FEEDEX Kft.)  
**Website:** [touchbud.com](https://touchbud.com)

Please retain the applicable copyright and attribution notices when redistributing the project or derivative works, in accordance with Apache 2.0. See [NOTICE](NOTICE) for project and upstream attribution.

## License

Apache License 2.0. See [LICENSE](LICENSE) and [NOTICE](NOTICE).

[Experimental unstable-network resilience roadmap and API status](docs/UNSTABLE_NETWORKS.md) — progress-aware deadlines, bounded reconnect, link measurement and qualified profile selection; resumable staging has an experimental coordinator and JVM reference endpoint; Android/RemoteDroid transport and physical qualification remain open.
