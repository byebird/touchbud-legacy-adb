# Touchbud Legacy ADB 1.0.0 RC1

Release candidate, not a stable release. The source version is 1.0.0-rc.1; the Android tester uses versionCode 2 and supports host API 19+. The old 0.1.0 preview binaries remain unchanged.

## Evidence

- Predecessor source 1cc45603fb7bb33d19bfce010ad4e7fe9888324f: [emulator matrix #13](https://github.com/byebird/touchbud-legacy-adb/actions/runs/48949552868) passed 21/21 available native ADB target profiles (API 15–19, 21–36), and 17/17 APK builds/local simulated resume tests (API 19, 21–36).
- API 22 passed on retry after Maven HTTP 429; API 14, 20 and 37 lacked suitable emulator images.
- Windows/Linux and Android APK verification passed for that predecessor.
- The RC1 version metadata requires a fresh build and CI verification. The results above are not an assertion that the new binary has already passed.
- Real network-disconnect resume, physical exact-candidate verification and security/release gates remain open. See [checklist](../RELEASE_CHECKLIST.md).
- Debug-signed qualification APK; not a production RemoteDroid feature.

## Publication

Publish an immutable prerelease under tag `v1.0.0-rc.1` with the exact successful RC1 APK artifact and SHA256SUMS.txt. Do not rename or relabel the old 0.1.0 binary. The earlier preview-2 publishing job returned GitHub HTTP 403 (Resource not accessible by integration), so a repository-authorized release publisher is required. The source remains available under Apache-2.0.
