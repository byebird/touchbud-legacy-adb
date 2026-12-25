# Release checklist

Status as of 2026-12-25. The repository and Android debug tester previews are public; this is not a declaration of production readiness or complete legacy compatibility. See [field evidence](FIELD_TESTS.md).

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

- [x] [Exact RC `f2a1fb7` in a production agent](FIELD_TESTS.md#exact-release-candidate-f2a1fb7-in-a-production-device-management-agent--2425-december-2026) (Android 9 host, 24–25 December 2026): API 19 handshake and classic shell, SHA-256-verified 3,525,228-byte pushes to API 19 and Android 9, and handshakes on Android 9–13 across several vendors.
- [x] Verified legacy handshake and shell on the exact release candidate (API 19 target, 24 December 2026).

[Physical qualification of the exact RC, 25 December 2026](FIELD_TESTS.md#physical-qualification-of-the-exact-release-candidate--25-december-2026) ([runner reports](docs/field-reports/2026-12-25/README.md)):

- [x] Standalone physical API 19 host qualification: Android tester on Android 4.4.4 / RK3188 against an Android 9 target, 11/11 including 1/10/50 MiB.
- [x] API 23 repeated on the release candidate: desktop runner against the Android 6.0.1 legacy daemon 11/11 (1/10/50 MiB); Android tester as API 23 host 10/10 and 11/11 (1/10/50 MiB).
- [x] 1/10/50 MiB with SHA-256 on the release candidate against a legacy daemon (protocol `0x01000000`, 4096-byte payload, no features) and from an API 19 host.
- [x] Authorization on the exact release candidate: unanswered, refused and approved prompts (API 19 host, Android 9 daemon). Refused and unanswered both end in `AdbUnauthorizedException` after the 60 s window; Android 9 adbd sends nothing on refusal, so they cannot be told apart.
- [x] Forced transfer disconnect on the exact release candidate against the Android 6.0.1 legacy daemon: DROP (TCP reset) and STALL (black hole) both fail cleanly, leave no partial file, replay no writes and allow a verified push on a fresh connection.
- [x] SHA-256-verified pushes to the KitKat target up to 19,805,994 bytes on the exact release candidate (production agent, trusted key).
- [x] Documented: this KitKat daemon serves one TCP connection at a time (see README, Compatibility and limitations).

## Remaining qualification and release gates

- [ ] Confirm rights to release the extracted code and preserve all applicable upstream and third-party notices.
- [ ] Audit the exact public snapshot and full history for secrets, customer identifiers and private application content; run dependency and secret scans and resolve findings. A pattern scan of all 162 commits on 2026-12-25 found no private keys, tokens, customer names, device serials or MAC addresses; a dedicated secret scanner and a dependency scan remain.
- [ ] 50 MiB transfer to a KitKat target with the tester. On the tested device the approval dialog cannot be reached remotely (a full-screen kiosk app covers it), and the production agent's push budget (540 s) allows about 20 MB at that link speed.
- [ ] Forced transfer disconnect on KitKat hardware (passed on the Android 6 legacy daemon).
- [ ] API 19 host self-test against its own daemon, including authorization.
- [ ] Add a separate authorization preflight and clearer pending/denied/timeout feedback.
- [ ] Repeat modern-target regression against the exact release candidate and record model, firmware, transport and results across additional vendors. Partial: full suite against Android 9 (Amlogic S905X3) from an API 19 host, a verified push on Android 9, and handshakes on Android 9–13 (Amlogic, Rockchip, X4/X4Q).
- [ ] Verify release-candidate provenance, licenses and dependency inventory; confirm private vulnerability reporting is enabled before a stable release.
- [ ] Maven Central: namespace `io.github.byebird` (verified through the GitHub account), signed sources and Javadoc. The `release` profile and the manual [publish workflow](.github/workflows/publish-central.yml) are prepared; the upload waits in the Central Portal until the maintainer publishes it.

## Unstable-network qualification

See [resilient transfer design](docs/UNSTABLE_NETWORKS.md).

- [ ] Verify progress-aware idle and fixed hard deadlines on physical legacy hardware. Partial: a stalled transfer on the Android 6 legacy daemon ended at the fixed 45 s operation deadline.
- [ ] Validate bounded reconnect with trusted keys, expected identity and no write replay. Partial: after a forced DROP or STALL on the Android 6 legacy daemon, no write was replayed and a fresh connection completed a verified push; automatic bounded reconnect was not exercised.
- [ ] Validate authenticated link measurements and qualified frame recommendations.
- [ ] Qualify the implemented resumable coordinator and JVM reference endpoint (manifest, verified chunks, atomic publication, explicit cleanup); implement authenticated Android/RemoteDroid endpoint, capability negotiation, session quotas, durable commit state, automatic retention/expiry and physical interruption tests before deployment.
- [ ] Integrate qualified behavior into RemoteDroid; expose phase/progress and distinct offline, stalled and verified states. The RC sources are vendored in agent 0.3.84 and later (verified push in use); resumable staging is compiled in but not used there.

## Upstream contribution

Before proposing patches to dadb, reproduce each issue against its current upstream branch. If fixed already, document the result and do not duplicate the patch. Otherwise submit separate minimal fixes for banner parsing, classic shell behavior, acknowledged writes, and partial-array checksum handling, with tests. Include no customer information or private application code unrelated to the issue.
