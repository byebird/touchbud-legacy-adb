# Release checklist

Status as of 2026-12-11. The repository and Android debug tester previews are public; this is not a declaration of production readiness or complete legacy compatibility. See [field evidence](FIELD_TESTS.md).

## Verified milestones

- [x] Maven build with dadb/Okio, ABI and loopback tests; Windows and Ubuntu CI.
- [x] Public library physical qualification against Android 13: 11/11 checks, including independent SHA-256 read-back for 1, 10 and 50 MiB, timeout, cancellation and reconnection.
- [x] Embedded adapter on physical Android 4.4.4 target: authorized handshake, classic shell, multi-payload output, 3,525,228-byte paced push with target byte count and subsequent connection.
- [x] Separate Android API 23 and experimental API 19 debug APK builds with published checksums ([preview](https://github.com/byebird/touchbud-legacy-adb/releases/tag/android-tester-v0.1.0-preview)).
- [x] Physical API 19 installation, Dalvik startup, UI and authorization preflight; authorization not completed.
- [x] Project attribution and Apache 2.0 LICENSE/NOTICE present.

- [x] Experimental checksum-corrected framed SYNC candidate on physical Android 6.0.1 / API 23 Allwinner loopback: 11/11 checks, 1024-byte frame limit, native 1/10/50 MiB verified transfers and independent SHA-256 readback. Intermittent handshake retries remain observable.

## Remaining qualification and release gates

- [ ] Confirm rights to release the extracted code and preserve all applicable upstream and third-party notices.
- [ ] Audit the exact public snapshot and full history for secrets, customer identifiers and private application content; run dependency and secret scans and resolve findings.
- [ ] Verify independent public adapter handshake and shell against an authorized physical legacy target, including normal authorization and refusal handling.
- [ ] Complete authorized physical API 19 host qualification; carry the framed SYNC and checksum correction into the separate KitKat build and verify API 19 compatibility. API 23 loopback is qualified for the specific candidate above. Add clearer authorization preflight feedback.
- [ ] Expand native legacy 1/10/50 MiB SHA-256 qualification beyond the successful API 23 loopback run: authorized API 19 target and additional vendors. Source checksum unavailable for the earlier embedded 3,525,228-byte push.
- [ ] Test additional frame profiles (4096 next; 512/2048 as needed), forced transfer disconnect and cleanup, and repeat connection stability measurements. The API 23 run passed 100 sequential shell commands, deadline/cancellation and reconnect checks; those are not 100 independent TCP connections.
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
