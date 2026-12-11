# Release checklist

Status as of 2026-12-11. The repository and Android debug tester previews are public; this is not a declaration of production readiness or complete legacy compatibility. See [field evidence](FIELD_TESTS.md).

## Verified milestones

- [x] Maven build with dadb/Okio, ABI and loopback tests; Windows and Ubuntu CI.
- [x] Public library physical qualification against Android 13: 11/11 checks, including independent SHA-256 read-back for 1, 10 and 50 MiB, timeout, cancellation and reconnection.
- [x] Embedded adapter on physical Android 4.4.4 target: authorized handshake, classic shell, multi-payload output, 3,525,228-byte paced push with target byte count and subsequent connection.
- [x] Separate Android API 23 and experimental API 19 debug APK builds with published checksums ([preview](https://github.com/byebird/touchbud-legacy-adb/releases/tag/android-tester-v0.1.0-preview)).
- [x] Physical API 19 installation, Dalvik startup, UI and authorization preflight; authorization not completed.
- [x] Project attribution and Apache 2.0 LICENSE/NOTICE present.

## Remaining qualification and release gates

- [ ] Confirm rights to release the extracted code and preserve all applicable upstream and third-party notices.
- [ ] Audit the exact public snapshot and full history for secrets, customer identifiers and private application content; run dependency and secret scans and resolve findings.
- [ ] Verify independent public adapter handshake and shell against an authorized physical legacy target, including normal authorization and refusal handling.
- [ ] Complete physical API 19 and API 23 Android host qualification; add a separate authorization preflight and clearer pending/denied/timeout feedback.
- [ ] Native legacy push and independent read-back SHA-256 at 1/10/50 MiB; source checksum unavailable for the embedded adapter's recorded 3,525,228-byte push. Local disk copy and HTTP transfer results do not satisfy this gate.
- [ ] Test distinct sequential requests, forced transfer disconnect, timeout, cancellation and reconnection on legacy hardware; confirm cleanup.
- [ ] Repeat modern-target regression against the exact release candidate and record model, firmware, transport and results across additional vendors.
- [ ] Verify release-candidate provenance, licenses and dependency inventory; confirm private vulnerability reporting is enabled before a stable release.
- [ ] Optional: namespace ownership and signed source/documentation publication to Maven Central after verification.

## Upstream contribution

Before proposing patches to dadb, reproduce each issue against its current upstream branch. If fixed already, document the result and do not duplicate the patch. Otherwise submit separate minimal fixes for banner parsing, classic shell behavior, and acknowledged writes, with tests. Include no customer information or private application code unrelated to the issue.
