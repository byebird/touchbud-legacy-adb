# Legacy ADB for Java

A vendor-independent Java compatibility adapter for authorized ADB-over-TCP connections. It is intended for phones, tablets, TV boxes and embedded Android devices that expose compatible ADB services. Java applications can use it without running a local ADB server or replacing the device operating system.

**Status:** 0.1.0 development snapshot. The implementation is derived from a field-tested adapter in a maintained device-management application. The extracted public snapshot passed all 11 opt-in physical hardware checks on an Amazon Fire TV Stick 4K Plus (Android 13), including verified 1, 10 and 50 MiB transfers, deadlines, cancellation and reconnection. It is not yet a qualified legacy-device release. GitHub Actions has verified the Maven build on Java 17, including the dadb ABI and loopback tests, and all ten dependency-free protocol regression checks. Independent legacy-device hardware qualification remains a release gate.

**Field evidence:** On 11 December 2026, the original embedded adapter successfully connected to a physical RK3188 Android 4.4.4 device and ran a classic shell probe (protocol `0x01000000`, 4096-byte maximum payload, no advertised features). Source review confirms the shared implementation lineage. Historical production documentation also records a successful multi-megabyte transfer. See [FIELD_TESTS.md](FIELD_TESTS.md) for the anonymized observations, evidence boundaries and remaining tests.

## What it fixes

| Compatibility issue | Adapter behavior |
| --- | --- |
| Early daemons omit the `features=` field in the connection banner | Accepts the connection and treats feature negotiation as absent. |
| Devices without `shell_v2` do not recognize the newer shell service | Uses the classic `shell:` request for single commands. |
| Early daemons advertise a small maximum payload (often 4 KiB) | Waits for each file-transfer acknowledgement, even when the daemon advertises optional features. |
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

For another Maven project, after building and installing the local snapshot:

```xml
<dependency>
  <groupId>io.touchbud</groupId>
  <artifactId>legacy-adb</artifactId>
  <version>0.1.0-SNAPSHOT</version>
</dependency>
```

This version is **not published to Maven Central**.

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
- **Transfers:** use the public `push()` methods for the paced legacy path. Raw streams and direct `openSync()` are not paced by this adapter. Other dadb methods are delegated; they are not all guaranteed on legacy targets.
- **Operations:** the initial socket connection and authorization have deadlines. Operations on an established connection have a deadline when run through `runWithTimeout`.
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

## Android hardware tester (API 23+)

The [Android tester](android-tester/README.md) compiles the same public adapter source files into a separate APK, with an explicit target, opt-in ADB key offer, fixed qualification checks and local report export. It can test an authorized local daemon via loopback or another private-LAN device. Obtain the debug APK and checksum from the [Android tester APK workflow](https://github.com/byebird/touchbud-legacy-adb/actions/workflows/android-tester.yml). Android 6 runtime qualification remains pending until an actual device run completes.

## Upstream

The preferred long-term outcome is to contribute generally useful, tested fixes to dadb itself. This adapter is intentionally small. Bug reports and improvements that apply to other implementations are welcome; never include private device keys, network addresses, customer data or logs containing credentials.

## Project and attribution

**Project founder and maintainer:** [Balázs Szaradics MSc. (byebird)](https://github.com/byebird)  
**Project:** Touchbud / Feedex Ltd. (FEEDEX Kft.)  
**Website:** [touchbud.com](https://touchbud.com)

Please retain the applicable copyright and attribution notices when redistributing the project or derivative works, in accordance with Apache 2.0. See [NOTICE](NOTICE) for project and upstream attribution.

## License

Apache License 2.0. See [LICENSE](LICENSE) and [NOTICE](NOTICE).
