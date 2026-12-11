# Legacy ADB Tester for Android — experimental KitKat branch

This experimental branch targets API 19. It is not a qualified release; use authorized test devices, not production displays. The API 23 preview remains on main.

**Physical evidence (2026-12-11):** the published KitKat build installed and launched on an RK3188 Android 4.4.4 device, generated a report and reached RSA authorization. The key was not approved within 60 seconds; subsequent tests were not run. Complete Dalvik/library qualification remains pending. See [field results on main](https://github.com/byebird/touchbud-legacy-adb/blob/main/FIELD_TESTS.md).

[Download KitKat preview APK](https://github.com/byebird/touchbud-legacy-adb/releases/download/android-tester-v0.1.0-preview/LegacyAdbTester-KitKat-debug.apk) · [SHA-256 checksums](https://github.com/byebird/touchbud-legacy-adb/releases/download/android-tester-v0.1.0-preview/SHA256SUMS.txt). The published APK was built from commit a2c593033ec57eb029e6b849543a290fa9bcdbb9; this documentation update does not rebuild it.

An opt-in hardware qualification application for the **same Java source files** used by the desktop Maven library. The test harness is an Android adaptation of HardwareQualification.java; the adapter is compiled directly from the repository's src/main/java, not copied or reimplemented.

- Application ID: io.touchbud.legacyadb.tester.kitkat
- Android host: API 19 (Android 4.4) or newer, experimental. Passing lint and APK signing verification do not establish runtime compatibility. The pinned dadb and Okio dependencies still require Dalvik/runtime qualification.
- Target: an explicitly authorized IPv4 TCP ADB endpoint on the local network or loopback.
- Java 17, AGP 8.5.2, Gradle 8.7, compile SDK 34, core library desugaring 2.0.4.
- Dependencies: dadb 1.2.7 and Okio 3.6.0, matching the desktop adapter.

## Build and installation

From a clean Git checkout with JDK 17, Android SDK 34 and Gradle 8.7:

```sh
gradle -p android-tester --no-daemon assembleDebug lintDebug
```

The Android tester APK workflow builds and uploads LegacyAdbTester-KitKat-debug.apk plus SHA256SUMS.txt as an Actions artifact after lint and APK signature verification for API 19. Debug signing is for qualification only; a separately built APK may have a different debug signing key. Do not replace an installed package signed with an unrelated key without explicit approval; uninstalling the tester removes its private key and reports.

Install the APK on an authorized test device using its normal installation mechanism. It is a separate application and does not update Touchbud Play or RemoteDroid. The tester does not enable TCP ADB, grant debugging permissions or request root.

## Use

1. Open Legacy ADB Tester. The default endpoint 127.0.0.1:5555 and the host's model are suitable for a self-test if its TCP daemon is already listening and accessible.
2. To test another device, enter its private IPv4 address, port and exact ro.product.model.
3. For a first connection, enable the optional key-offer checkbox only if you intend to approve the target's standard ADB authorization dialog. The test key is generated in private app storage. Never copy or share its private key. Existing keys of other apps are untouched.
4. Choose whether to include the 50 MiB transfer. The standard run tests 1 and 10 MiB. Keep the application visible and approve the expected authorization prompt if needed.
5. Press Run hardware tests. The expected model is checked before any file transfer. No arbitrary commands are accepted.
6. Review the report and use Export report or Share report text. A device without a document picker may still show the report for inspection. No report or device identifier is uploaded automatically.

## Qualification

The runner checks connection, device identity, shell output, verified push and independent pull, SHA-256, timeout, cancellation, reconnection and 100 sequential commands. It writes only uniquely named test files in /data/local/tmp and private local cache. Cleanup is attempted even after failure. Use a test device with adequate storage and stable power/network. Interruption by the operating system can leave temporary files; a failed cleanup is not a pass.

Reports contain the source Git revision, Android host version, target model/version/SDK/ABI and test results. They omit network addresses, keys and serial numbers. Review reports before publication. A successful build alone is not a hardware test. A successful self-test on Android 4.4 can qualify both the Android client runtime and its local legacy daemon if the reported protocol/feature negotiation actually takes the legacy path.

Apache License 2.0. See the repository LICENSE and NOTICE.
