# Release checklist

Status as of 2026-12-12. The repository and Android debug tester previews are public; this is not a declaration of production readiness or complete legacy compatibility. See [field evidence](FIELD_TESTS.md).

Current version: **1.0.0 RC1**. Version metadata changed after the emulator-qualified predecessor; rerun the matrix and APK/JVM build before publishing this candidate. See [RC1 release notes](docs/RELEASE_1.0.0_RC1.md).

## Verified milestones

- [x] Maven build with dadb/Okio, ABI and loopback tests; Windows and Ubuntu CI.
- [x] Public library physical qualification against Android 13: 11/11 checks, including independent SHA-256 read-back for 1, 10 and 50 MiB, timeout, cancellation and reconnection.
- [x] Embedded adapter on physical Android 4.4.4 target: authorized handshake, classic shell, multi-payload output, 3,525,228-byte paced push with target byte count and subsequent connection.
- [x] Separate Android API 23 and experimental API 19 debug APK builds with published checksums ([preview](https://github.com/byebird/touchbud-legacy-adb/releases/tag/android-tester-v0.1.0-preview)).
- [x] Physical API 19 installation, Dalvik startup, UI and authorization preflight; authorization not completed.
- [x] Project attribution and Apache 2.0 LICENSE/NOTICE present.

- [x] Experimental desktop Java adapter on Android 4.4.4 / RK3188: separate 1 and 10 MiB runs, each 9/9 selected checks passed, SHA-256 and cleanup verified.
- [x] Experimental Android 6.0.1 loopback tester: 11/11 physical checks, including 1/10/50 MiB and 100 sequential shell commands.
- [x] Experimental 10 MiB KitKat source: 27/27 automated tests and live transfer measurements.

- [x] [Emulator CI #13](https://github.com/byebird/touchbud-legacy-adb/actions/runs/48949552868): 21/21 available native ADB profiles and 17/17 APK/local simulated resume tests; API 22 recovered after Maven HTTP 429. API 14, 20, 37 not run. This does not close physical or real-network interruption gates.

## Remaining qualification and release gates

- [ ] Confirm rights to release the extracted code and preserve all applicable upstream and third-party notices.
- [ ] Audit the exact public snapshot and full history for secrets, customer identifiers and private application content; run dependency and secret scans and resolve findings.
- [ ] Repeat verified legacy handshake and shell on the exact release candidate; complete authorization/refusal coverage. Experimental desktop KitKat handshake and shell already passed.
- [ ] Complete standalone physical API 19 host qualification and repeat API 23 on release candidate; add a separate authorization preflight and clearer pending/denied/timeout feedback.
- [ ] Complete 50 MiB KitKat transfer and repeat 1/10/50 MiB on the release candidate; source checksum unavailable for the embedded adapter's recorded 3,525,228-byte push. Local disk copy and HTTP transfer results do not satisfy this gate.
- [ ] Forced transfer disconnect and exact-release-candidate regression; sequential shell, timeout, cancellation, reconnection and cleanup already passed on experimental KitKat and Android 6.
- [ ] Repeat modern-target regression against the exact release candidate and record model, firmware, transport and results across additional vendors.
- [ ] Verify release-candidate provenance, licenses and dependency inventory; confirm private vulnerability reporting is enabled before a stable release.
- [ ] Optional: namespace ownership and signed source/documentation publication to Maven Central after verification.

## Unstable-network qualification

See [resilient transfer design](docs/UNSTABLE_NETWORKS.md).

- [ ] Verify progress-aware idle and fixed hard deadlines on physical legacy hardware.
- [ ] Validate bounded reconnect with trusted keys, expected identity and no write replay.
- [ ] Validate authenticated link measurements and qualified frame recommendations.
- [ ] Qualify the implemented resumable coordinator and JVM reference endpoint (manifest, verified chunks, atomic publication, explicit cleanup); implement authenticated Android/RemoteDroid endpoint, capability negotiation, session quotas, durable commit state, automatic retention/expiry and physical interruption tests before deployment.
- [ ] Integrate qualified behavior into RemoteDroid; expose phase/progress and distinct offline, stalled and verified states.

## Upstream contribution

Before proposing patches to dadb, reproduce each issue against its current upstream branch. If fixed already, document the result and do not duplicate the patch. Otherwise submit separate minimal fixes for banner parsing, classic shell behavior, acknowledged writes, and partial-array checksum handling, with tests. Include no customer information or private application code unrelated to the issue.
