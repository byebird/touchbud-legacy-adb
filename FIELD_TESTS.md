# Hardware field evidence

This document distinguishes measurements of the original embedded adapter from tests of this extracted Java library. The original implementation has been used on physical devices; the separate, evolved public snapshot has now passed a modern Android hardware qualification and has also been launched on a physical API 19 host; complete independent legacy-device qualification remains pending.

## 2026-12-11 — classic ADB probe, original embedded adapter

| Item | Observed |
| --- | --- |
| Target | Rockchip RK3188, Android 4.4.4 (API 19, inventory-reported OS) |
| Transport | Authorized ADB over TCP on a private LAN |
| Client application | Android device-management agent, reported version 0.3.74 |
| Operation | Read-only neighbour probe |
| Protocol | 0x01000000 |
| Negotiated maximum payload | 4096 bytes |
| Advertised features | None |
| Paced push availability | Reported available |
| Model query | `rk3188` |
| Probe completion | `(ok)` |

Redacted transcript excerpt (operator-provided screenshot):

```text
link: protocol 0x01000000, max payload 4096 bytes, features none announced, paced push
$ getprop ro.product.model
rk3188
...
(ok)
```

The versioned original source was reviewed: its probe creates the connection through LegacyAdb, emits the matching link diagnostic, and queries the model using the classic shell fallback when shell v2 is absent. Its dependency pins are dadb 1.2.7 and Okio 3.6.0, matching this library. This is strong source/log evidence for the original adapter, not an APK binary attestation. The screenshot does not independently establish the identity of the source device or which authorization mechanism was used.

**Passed:** connection and feature negotiation, classic shell model query, probe completion on the legacy target. **Not exercised:** actual paced file transfer (the log only reports availability), checksum verification, cancellation, timeout recovery, authentication refusal, or modern-target regression. The probe did not change device settings or install software.

## Historical production evidence — 2026-09-23

Original project documentation records a successful transfer of a 3,525,177-byte APK to an RK3188 Android 4.4.4 device, a matching byte count, successful installation, and an updated helper reporting back automatically. These are historical documented results, not a new independent measurement or cryptographic read-back verification.

## Source lineage comparison

Compared the original agent version 0.3.74's `LegacyAdb.java` (Git blob `8ea95f74cdc63c5f81a554b340663c5c01ed6407`) against the public source at commit `ac96f52113d168f2ddbc4e0ddbab8ee154459da5` ([LegacyAdb.java](https://github.com/byebird/touchbud-legacy-adb/blob/ac96f52113d168f2ddbc4e0ddbab8ee154459da5/src/main/java/io/touchbud/legacyadb/LegacyAdb.java), blob `723a0026d95389a7ec48f18951d5ef818093b542`).

Method: trim each line, omit blank lines and lines beginning with conventional Java comment markers, and calculate the longest common subsequence of exact remaining lines. This is a textual comparison, not semantic equivalence or a binary match. It finds **302 ordered exact line matches out of 368 original lines and 474 public lines** (82.1% of the original filtered lines). Shared boilerplate and braces count; the metric excludes the separately extracted protocol helper.

| Component | Comparison |
| --- | --- |
| Handshake before banner parsing | Identical after the stated line normalization, including CNXN, optional AUTH signature/public-key exchange, and refusal handling |
| Missing-feature parsing | Same algorithm, extracted into LegacyProtocol with minor syntax changes |
| Classic shell | Identical service selection and `shell:` opening statements; output normalization extracted into a helper |
| Negotiated payload | Same peer-provided value, with additional bounds validation in the public version |
| Paced transfer | Shared write/ACK mechanism, refactored into PacedSender with explicit failure handling and small-payload selection |
| Diagnostic | Identical protocol/payload/features format string |
| Extra public functionality | Operation deadlines, cancellation, device information, SHA-256 verified uploads |

**Conclusion:** the public code is demonstrably derived from the field-tested adapter, but the Git blobs are different and the implementations are not byte-for-byte identical. The successful production probe supports the common handshake and classic-shell design, not an independent hardware pass for the entire public artifact.

## 2026-12-11 — public artifact on physical Android 13

**PASS: 11/11 hardware checks.** The extracted public library was built and run on Windows 11 with Java 17 and Maven, directly against an authorized physical Amazon Fire TV Stick 4K Plus running Android 13 (API 33, armeabi-v7a), via TCP ADB. This test did not use the embedded production adapter or adb CLI for the qualification operations.

Tested source: [54ce5c3a7bffdf46834f3c6e14bb14d1411bf72c](https://github.com/byebird/touchbud-legacy-adb/commit/54ce5c3a7bffdf46834f3c6e14bb14d1411bf72c). Report UTC: 2026-12-11T12:08:02.396595600Z. Negotiated protocol 0x01000001, maximum payload 1048576 bytes, shell_v2 advertised.

| Operation | Result | Duration |
| --- | --- | ---: |
| Handshake, authorization and device identity | PASS | 376 ms |
| Shell output | PASS | 64 ms |
| 1 MiB verified push, independent pull, SHA-256 and cleanup | PASS | 667 ms |
| 10 MiB verified push, independent pull, SHA-256 and cleanup | PASS | 4236 ms |
| 50 MiB verified push, independent pull, SHA-256 and cleanup | PASS | 13265 ms |
| Sleep preflight | PASS | 1093 ms |
| Operation timeout closes transport | PASS | 330 ms |
| Reconnect after timeout | PASS | 63 ms |
| Cancellation preserves interrupt flag | PASS | 190 ms |
| Reconnect after cancellation | PASS | 59 ms |
| 100 sequential shell commands | PASS | 3823 ms |

An earlier run at commit 94efcec96fd9de3dbdb7d2dd777d235324ccf47d passed eight checks but reported FileSystemException for all three file checks. Inspection of the actual pinned dadb 1.2.7 bytecode found that its File overloads open local Sources/Sinks without explicitly closing them. The adapter now owns and closes these handles with try-with-resources on both modern and legacy paths; the hardware runner also retains primary errors if cleanup fails. After the fix, all eleven checks passed. The original exception report did not include a stack trace, so the precise original exception site was not independently captured.

A clean Windows build on the test host passed all 13 Maven tests; [CI](https://github.com/byebird/touchbud-legacy-adb/actions/runs/48779108400) also passed on both Windows and Ubuntu, including the new file-handle regression. The physical run establishes modern-device compatibility for this snapshot, not independent legacy-target hardware qualification or proof of the paced transfer path on physical hardware.

## 2026-12-11 — physical RK3188 follow-up, embedded adapter and standalone KitKat preview

Operator-provided command transcripts establish two distinct test tracks. No customer names, network addresses, identifiers or ADB key material are included.

### Embedded production adapter: Android 9 host → Android 4.4.4 target

Target properties independently queried: Android 4.4.4, API 19, rk3188, armeabi-v7a, shell UID 2000, RSA authorization enabled. Negotiated protocol 0x01000000, 4096-byte payload, no advertised features, paced push reported.

| Check | Result | Evidence |
| --- | --- | --- |
| Authorized handshake and classic shell | PASS | Repeated successful shell commands |
| Sequential output within one shell | PASS | All 100 numbered lines received |
| Multi-payload shell output | PASS | All 200 numbered lines with 36-character suffix received (9,092 expected bytes with LF line endings) |
| Native paced ADB PUSH | PASS, size only | Published helper APK, 3,525,228 bytes on target; no installation |
| Native PUSH destination MD5 | Recorded | 53f5def881877ceef58224275c063406; source checksum unavailable, so end-to-end equality unverified |
| New authorized connection after PUSH | PASS | RECONNECT_OK, correct model and continuing uptime |
| Target-local 1 MiB write/copy | PASS | 1,048,576 bytes; both MD5 b6d81b360a5672d80c27430f39153e2c; cmp succeeded |
| Target-local 10 MiB write/copy | PASS | 10,485,760 bytes; both MD5 f1c9645dbc14efddc7d8a322685f26eb; cmp succeeded |
| Diagnostic scratch cleanup | PASS | Same rounded free-space reading before and after the diagnostic batch |
| Final APK staging cleanup | PASS | Both temporary APK paths confirmed absent; 665.0 MB free |
| Signage foreground activity | PASS | Same resumed player activity before/after diagnostic batch and after final cleanup; visual playback not independently verified |

The 1/10 MiB file checks were target-local disk operations, not ADB PUSH/PULL tests. The numbered output loops were each a single shell command, not 100 or 200 separate ADB requests. A post-PUSH connection succeeded; forced timeout and cancellation recovery were not qualified.

### Standalone experimental KitKat host application

Tested build: [a2c593033ec57eb029e6b849543a290fa9bcdbb9](https://github.com/byebird/touchbud-legacy-adb/commit/a2c593033ec57eb029e6b849543a290fa9bcdbb9), [preview release](https://github.com/byebird/touchbud-legacy-adb/releases/tag/android-tester-v0.1.0-preview).

| Check | Result | Evidence |
| --- | --- | --- |
| Source APK integrity | PASS | 2,317,954 bytes; SHA-256 92d7d03712cedae8f86c2e0b9e9235a2a2c19a4bdfde2c793b6a137e045eff0b verified on Android 9 |
| LAN HTTP delivery to API 19 | PASS | Same size and MD5 bdce49c4548896450ca85b4d34c9dbe8 at both ends |
| APK installation | PASS | Package manager returned Success |
| Dalvik startup and UI | PASS | Running process, resumed activity and UI hierarchy; no AndroidRuntime error in inspected log |
| Runner reaches authentication preflight | PASS | Report generated on API 19 |
| Untrusted key, offer disabled | FAIL (authorization) | AdbUnauthorizedException after 106 ms |
| Untrusted key, explicit offer enabled | FAIL (authorization) | AdbUnauthorizedException after 60,185 ms; system log recorded receipt of public key and start of Android confirmation activity |
| Remaining independent hardware qualification | NOT RUN | Dependent checks omitted after authentication failure |

The HTTP transfer used a one-shot LAN file response and legacy BusyBox wget; it is not evidence of native ADB sync. MD5 here checks accidental corruption only, not authenticity. The standalone app was installed and executed on a physical KitKat host, but successful authorized operation of the public adapter on that host is still unverified. No private key was exported or copied, and RSA authorization remained enabled. The original player was confirmed in the foreground at the end; the tester remains installed.

### Lessons and next steps

- Separate embedded-adapter target qualification from independent public-adapter host/runtime qualification. Do not equate installation or a working UI with a complete library pass.
- Legacy devices may lack SHA-256 utilities, modern shell features and HTTPS download support. For native sync verification, independently pull back and hash on the trusted client.
- Offer an explicit, separate authorization preflight with clear timeout/denial status and a longer opt-in approval window. Keep normal Android consent and preserve existing access.
- An optional management-agent qualification module may reuse its existing authorized connection internally, without exporting keys or changing trust settings. Report host and target OS independently; use bounded tests, unique scratch files, cancellation and cleanup, and preserve production workloads.
- Outstanding: independently authorized public adapter on API 19; native verified 1/10/50 MiB push/pull on legacy target; 100 distinct ADB operations; forced timeout/cancellation and recovery on legacy hardware.

## Qualification of the extracted public snapshot

The public implementation retains the core compatibility mechanisms but extends them, including small-payload pacing selection, explicit operation deadlines and cancellation, and SHA-256 read-back verification. The December probe and historical measurements must not be represented as execution of the extracted artifact.

| Public snapshot test | Status |
| --- | --- |
| Maven build, dadb ABI and loopback tests | Verified in CI |
| Dependency-free protocol regression tests | Verified (10 checks) |
| Physical-device execution of the extracted artifact | Full qualification PASS on Android 13; API 19 host startup verified, authorization blocked |
| Verified file transfer on physical hardware | PASS on Android 13 (1, 10, 50 MiB) |
| Legacy and modern target regression matrix | Modern target PASS; embedded legacy target checks recorded; independent legacy qualification pending |

See [RELEASE_CHECKLIST.md](RELEASE_CHECKLIST.md) for remaining gates. Public reports omit customer identifiers, network addresses, device IDs, credentials and private repository links.


## Physical Android 6.0.1 / API 23 host and loopback target (2026-12-11)

Operator-provided output from the Android preview built at
`c61fcfb691258eee86f281d783282d33fa3244aa`. ARM64 Allwinner test board,
legacy protocol 0x01000000, negotiated payload 4096 bytes, no advertised
features, paced push. An initial run timed out during the first CNXN read.
A subsequent directly started run completed 7 of 11 checks successfully.

- PASS: handshake and identity, sleep preflight, timeout, reconnect after
  timeout, cancellation, reconnect after cancellation, 100 sequential shell
  commands (10,463 ms; not 100 independent TCP connections).
- FAIL: classic shell check timed out during a fresh connection handshake,
  not during interpretation of the command output.
- FAIL: 1, 10 and 50 MiB verified transfers, all during native SYNC push after
  exactly 93 acknowledged protocol bytes; independent pull and SHA-256
  comparison did not execute. No test payload remained visible in the
  subsequent temporary-directory listing. Local file copy tests are
  separately successful and are not native ADB transfers.

The 93 bytes are consistent with the SEND header and full destination
specification; they do not represent 93 bytes of file content. The cause
of the peer close remains unverified. The experimental Android 6 branch
uses short unique names and mode 0644 for synthetic classic-target test
files, compares both name lengths and 0600/0644 on transfer failure,
retries a transient connection timeout once without a new key offer, and
attempts to retain a queued SYNC FAIL reason before stream cleanup.
Regression tests cover the pinned queue ABI, bounded FAIL decoding and
the 93-byte early-close case. CI and a new physical run are required before
claiming a fix; no device authorization settings are changed.


### Android 6 framed SYNC experiment

A follow-up build (`9f2cfc7eeafa0f898ad5457f86a92b36c7b07efa`) returned
8 PASS / 2 FAIL on the 1 and 10 MiB profile (50 MiB not selected). Both
transfers and all four short/long path and 0600/0644 diagnostic combinations
failed while waiting for an ADB acknowledgement with EOFException.
The test recovered from several initial connection timeouts using its one
retry. The board subsequently reported an adbd PID change; kernel init
reported service exit status 255 and automatic restart. This is evidence of
a daemon exit, not proof of a crash mechanism or causal attribution to a
particular packet. No new tombstone was reported.

Experimental implementation on this branch:
- Native SYNC v1 SEND and RECV requests combine header and path; each DATA
  record contains header plus data and fits the selected ADB WRTE limit.
- Select 512 / 1024 / 2048 / 4096-byte maximum complete record (including
  eight-byte header), capped at the negotiated maximum. Default 1024.
- Keep per-packet acknowledgement, normal DONE/OKAY and successful QUIT
  exchange. Preserve bounded FAIL reason when available and record transfer
  phase and acknowledged file bytes; close failed transports, do not replay
  a partially written transfer.
- Keep the modern dadb path and full SHA-256 readback. Revalidate target model
  before scratch writes and cleanup; observe daemon identity when possible.
  Stop further file transfers after failure, stop remaining checks after a
  detected daemon restart. No automatic sweep of packet sizes after failure.
- No changes to target firmware, authentication, SELinux, network settings
  or production agent. One operator-selected lab run at a time; stop if
  the daemon exits. Native transfer compatibility remains unverified until
  a new physical run succeeds.

The synthetic frame and loopback tests verify host-side record layout,
integrity, error handling and closure; they cannot reproduce every
vendor daemon implementation. Do not equate CI with a physical pass.

### Framed SYNC: final short-frame checksum defect (2026-12-11)

Physical Android 6.0.1 loopback run of `b7767b4de7f6`, 1024-byte frame
profile: the 1 MiB push acknowledged 1,048,512 file bytes (1032 complete
1016-byte DATA payloads) before EOF on the final 64-byte DATA payload.
The next transfer was skipped. The observed adbd PID remained unchanged
and the kernel restart history showed no new entry. No complete verified
file transfer was achieved.

Source inspection of the pinned dadb 1.2.7 AdbWriter shows that its WRTE
checksum sums the entire byte array, despite writing only the specified
offset/length slice. This is incompatible with a partially filled reused
buffer carrying stale nonzero bytes. The experimental adapter now passes
an exactly sized array for partial frames. The loopback test checks actual
WRTE checksums and includes three full 1016-byte DATA frames followed by a
64-byte tail, plus the normal DONE and QUIT exchanges. This fixes a concrete
client-side defect; physical confirmation and SHA-256 readback are still
required. Do not claim that a previous daemon exit was definitively caused
by this defect.


### Physical API 23 qualification PASS — checksum-corrected framed SYNC

On 2026-12-11 the operator supplied screenshots from the Android tester
build `fbc360aea88a` (checksum correction), using the 1024-byte complete
SYNC frame profile (1016-byte maximum DATA payload). Host and target were
the same physical Allwinner ARM64 Android 6.0.1 / API 23 lab board via
loopback. Negotiated ADB version 0x01000000, max payload 4096 bytes,
no advertised features.

| Check | 1/10 MiB run | 1/10/50 MiB run |
| --- | --- | --- |
| Handshake and identity | PASS | PASS |
| Classic shell | PASS | PASS |
| 1 MiB verified native push, independent pull, SHA-256, cleanup | PASS (2377 ms) | PASS |
| 10 MiB verified native push, independent pull, SHA-256, cleanup | PASS (15292 ms) | PASS |
| 50 MiB verified native push, independent pull, SHA-256, cleanup | Not selected | PASS |
| Sleep preflight | PASS | PASS |
| Operation timeout closes transport | PASS | PASS |
| Reconnect after timeout | PASS | PASS |
| Cancellation preserves interrupt flag | PASS | PASS |
| Reconnect after cancellation | PASS | PASS |
| 100 sequential shell commands | PASS | PASS (5749 ms) |
| Final result | **10/10 PASS** | **11/11 PASS** |

The full-run screenshot records the aggregate result and trailing checks;
individual 50 MiB timing is not visible. The 1/10 MiB timings are from the
earlier run. Several fresh handshakes still timed out and recovered on the
single permitted retry; reported check durations can include connection
setup and retry time. This is not a claim of zero connection failures.
No new key offer was used. The screenshots are operator evidence, not an
independent automated capture. Post-run daemon history was not supplied
for the final successful run.

The checksum fix plus framed SYNC is now physically qualified for this
specific host/target and profile. Other frame profiles, API 19 authorization
and transfers, and physical modern regression on the exact new candidate
remain open. Preserve the prior release and production agent until those
gates are reviewed.


### Physical API 23 qualification PASS — 4096-byte profile

On 2026-12-11 the operator supplied screenshots of a further full run on
the same physical Allwinner Android 6.0.1 / API 23 ARM64 loopback board,
using the checksum-corrected tester and the 4096-byte complete SYNC
frame profile (4088-byte maximum DATA payload).

| Check | Result | Duration |
| --- | --- | ---: |
| Handshake and identity | PASS | 132 ms |
| Classic shell | PASS | 52 ms |
| 1 MiB verified native push, independent pull, SHA-256, cleanup | PASS | 1819 ms |
| 10 MiB verified native push, independent pull, SHA-256, cleanup | PASS | 9433 ms |
| 50 MiB verified native push, independent pull, SHA-256, cleanup | PASS | 44854 ms |
| Sleep preflight | PASS | 1071 ms |
| Operation timeout closes transport | PASS | 305 ms |
| Reconnect after timeout | PASS | 41 ms |
| Cancellation preserves interrupt flag | PASS | 160 ms |
| Reconnect after cancellation | PASS | 33 ms |
| 100 sequential shell commands | PASS | 5665 ms |
| Final result | **11/11 PASS** | |

Compared with the earlier 1024-byte 1/10 MiB run, the measured 1 MiB
and 10 MiB check durations fell by about 23% and 38%, respectively.
These are individual end-to-end measurements, including integrity checks
and cleanup, not isolated wire throughput or repeated benchmarks.
The 4096-byte profile is a preferred candidate for this tested firmware;
1024 remains the conservative default pending broader regression.
The 512/2048 profiles, authorized KitKat run and exact-candidate modern
hardware regression remain open. No production agent was changed.


## Physical Android 4.4.4 target qualification — 2026-12-11

**PASS: 9/9 selected hardware checks.** Operator-provided console output from the Windows Java 17 desktop runner at [7d2fe1660f85480c7ff7c6125e5f494eaf309346](https://github.com/byebird/touchbud-legacy-adb/commit/7d2fe1660f85480c7ff7c6125e5f494eaf309346), against an authorized physical RK3188 Android 4.4.4 / API 19 target over a private VPN. Report started 18:22:28 UTC. The existing authorized local key was used without a new key offer. Maven passed all 25 tests; [CI run 81](https://github.com/byebird/touchbud-legacy-adb/actions/runs/48843480610) also passed.

| Check | Result | Duration |
| --- | --- | ---: |
| Handshake, authorization and device identity | PASS | 867 ms |
| Classic shell output | PASS | 343 ms |
| 1 MiB verified native push, independent pull, SHA-256 and cleanup | PASS | 137462 ms |
| Sleep preflight | PASS | 1657 ms |
| Operation timeout closes transport | PASS | 523 ms |
| Reconnect after timeout | PASS | 301 ms |
| Cancellation preserves interrupt flag | PASS | 411 ms |
| Reconnect after cancellation | PASS | 275 ms |
| 20 sequential shell commands | PASS | 2908 ms |

Earlier runs failed during local key parsing; the desktop-only PEM reader now accepts unencrypted PKCS#1 and PKCS#8 RSA keys with LF or CRLF line endings, covered by synthetic-key tests. The corrected build then timed out reading the first handshake response (before AUTH). After the operator disconnected the concurrent standard ADB client and allowed a brief pause, the Java runner succeeded. This is evidence of a possible connection-contention issue, not proof of the daemon's exact behavior.

The transfer check includes verified push, streamed read-back, independent pull and cleanup; 137.462 s is end-to-end duration, not isolated wire throughput. The 10/50 MiB tests and 100-command profile were not selected. Exact frame profile and post-run foreground state were not captured in the supplied report excerpt. The test did not install an APK or intentionally change firmware or authorization. This qualifies the **desktop client against an API 19 target**, not the standalone API 19 Android host application. The earlier modern Android 13 result used a different build; exact-candidate modern regression remains outstanding.

Next: add transfer phase/progress telemetry, evaluate 4096-byte frames on approved lab hardware, test longer transfers and repeat modern regression. Avoid concurrent client sessions on affected firmware until behavior is understood. No customer identifiers, local addresses, key material or local filesystem paths are included.


### Extended KitKat profile — transfer deadline reached (2026-12-11)

Operator console output from the same desktop runner, with the 1/10/50 MiB and 100-command profile requested. The handshake passed (1005 ms), classic shell passed (310 ms), and verified 1 MiB push, independent pull, SHA-256 and cleanup passed again (129297 ms). The 10 MiB check returned SocketTimeoutException after 603114 ms. The Windows PowerShell invocation then returned to the prompt with NativeCommandError; no 50 MiB or remaining check results were supplied. This is a timed-out operation, not evidence of corrupted bytes, and the final scratch-file cleanup and daemon health have not been independently confirmed. The prior 9/9 selected-check result remains valid for the smaller profile.

The default complete legacy frame size is 1024 bytes. Round-trip acknowledgement overhead over the VPN is a plausible contributor, but individual transfer phases and actual RTT were not captured. The desktop runner now offers an explicit frame profile for the verified push and its streamed read-back, retains the default profile for the separate independent pull, prints phase markers, preserves native diagnostics and stops further hardware checks after a failed transfer. Deadlines remain unchanged; first compare a bounded 1 MiB run at 4096 bytes on approved hardware before considering larger tests. These runner changes need CI and physical verification.


### KitKat 4096-byte outgoing frame profile — 9/9 PASS (2026-12-11)

Operator console output, desktop runner at [19d42294901d7529994c6064122d2f08328f000d](https://github.com/byebird/touchbud-legacy-adb/commit/19d42294901d7529994c6064122d2f08328f000d), report start 19:29:45 UTC. Before this run, the private VPN connection recovered; an authorized standard ADB check confirmed the expected model, 664.9 MiB free, no remaining qualification scratch files, and the signage player in the foreground. The standard ADB connection was then disconnected. The earlier VPN outage is documented as an observed connectivity failure, not an established consequence of the 10 MiB transfer.

| Check | Result | Duration |
| --- | --- | ---: |
| Handshake, authorization and device identity | PASS | 995 ms |
| Classic shell | PASS | 369 ms |
| 1 MiB verified native push, independent pull, SHA-256 and cleanup | PASS | 78082 ms |
| Sleep preflight | PASS | 1703 ms |
| Operation timeout closes transport | PASS | 504 ms |
| Reconnect after timeout | PASS | 297 ms |
| Cancellation preserves interrupt flag | PASS | 383 ms |
| Reconnect after cancellation | PASS | 286 ms |
| 20 sequential shell commands | PASS | 3067 ms |

The 4096-byte profile applied to outgoing frames during verified push and streamed verification, with independent pull retaining the 1024-byte default. The total check was 39.6% shorter than the previous 129297 ms run (1.66x ratio). These are separate end-to-end runs over a variable-latency VPN, not controlled throughput benchmarks. No larger transfers were selected.

Follow-up candidate adds phase timings and acknowledged/received byte counts, and uses the selected outgoing frame limit for independent pull as well. Incoming SYNC DATA record sizes remain controlled by the daemon; changing the outgoing RECV frame limit does not itself enlarge incoming packets or guarantee faster downloads. The 1024-byte default and existing deadlines remain unchanged. The follow-up requires CI and a new physical run; the full 10/50 MiB profile is still unqualified.


### KitKat 10 MiB qualification with phase instrumentation — 9/9 PASS (2026-12-11)

Desktop runner source `3e7deccff01b948d1bf25e68b35f5c9c3ade2767`, UTC report start 19:40:34.911680200. Rockchip RK3188, Android 4.4.4/API 19, armeabi-v7a, classic protocol 0x01000000, negotiated payload 4096, no announced features. Maven: 27 tests, zero failures/errors/skips. Selected outgoing legacy frame limit 4096 for all phases. Incoming DATA sizes remain daemon-controlled.

| Check | Result | Duration |
| --- | --- | ---: |
| Handshake, authorization and identity | PASS | 961 ms |
| Classic shell | PASS | 378 ms |
| 10 MiB verified native push, independent pull, SHA-256 and cleanup | PASS | 725385 ms |
| Sleep preflight | PASS | 1295 ms |
| Operation timeout closes transport | PASS | 548 ms |
| Reconnect after timeout | PASS | 380 ms |
| Cancellation preserves interrupt flag | PASS | 407 ms |
| Reconnect after cancellation | PASS | 288 ms |
| 20 sequential shell commands | PASS | 3378 ms |

Phase console timings: PUSH 241859 ms; VERIFY_PULL 232971 ms; INDEPENDENT_PULL 249113 ms. The independent SHA-256 matched; cleanup is included in the passing transfer check. Remote command observation returned a 120-second kill message at 38.5% PUSH, but a subsequent read of the completed local report and phase log confirmed that the Java process continued and finished successfully. Do not equate the remote command wrapper timeout with a Java transfer failure. Overall transfer check duration includes three data passes and cleanup; the verified push/readback pair stayed within its 10-minute deadline. 50 MiB remains untested on this KitKat host-target path. No firmware or trust configuration changes were made.

## Experimental results update — 2026-12-11

See the [full experimental field notes](https://github.com/byebird/touchbud-legacy-adb/blob/experiment/android6-framed-sync/FIELD_TESTS.md) for precise source revisions, hardware results and limitations. The experimental desktop KitKat adapter passed 9/9 selected physical checks in separate 1 MiB and 10 MiB runs. The 4096-byte profile 1 MiB check took 78.082 s (previous 1024-byte run: 129.297 s); the 10 MiB check took 725.385 s including verified push, streamed SHA-256, independent pull and cleanup. The 10 MiB source `3e7decc` passed 27/27 automated tests. Android 6.0.1 experimental loopback passed 11/11, including 50 MiB; Android 13 earlier desktop source passed 11/11. These are different builds, not a single release qualification. The attempted 50 MiB KitKat run did not start because TCP preflight failed. Standalone API 19 host authorization, exact-candidate modern regression and 50 MiB KitKat qualification remain open. No new release or APK is claimed.


## Emulator qualification — 12 December 2026

The candidate [`1cc4560`](https://github.com/byebird/touchbud-legacy-adb/commit/1cc45603fb7bb33d19bfce010ad4e7fe9888324f) completed [CI run #13](https://github.com/byebird/touchbud-legacy-adb/actions/runs/48949552868): **21/21 available native ADB target profiles passed** (API 15–19 and 21–36), including verified 1/10/50 MiB transfers, deadlines, cancellation and reconnection. **17/17 APK builds and local simulated resume tests passed** (API 19 and 21–36). API 22 passed on retry after a Maven Central HTTP 429; API 14, 20 and 37 had no suitable emulator image. Windows/Linux verification and the Android APK build passed. The host APK supports API 19 and later; API 15–18 were tested as targets only. These are emulator results, not full physical-device certification. Real network-disconnect resume, exact-candidate physical regression and the remaining [release gates](RELEASE_CHECKLIST.md) are open.

## Exact release candidate `f2a1fb7` in a production device-management agent — 24–25 December 2026

The six library source files of 1.0.0 RC1 ([`f2a1fb7`](https://github.com/byebird/touchbud-legacy-adb/commit/f2a1fb7)) were vendored unchanged into the RemoteDroid Android device-management agent 0.3.84. Each file was checked byte for byte (SHA-256) against `git show f2a1fb7:src/main/java/io/touchbud/legacyadb/<file>.java`, and agents 0.3.85 and 0.3.86 carry the same files. The agent pins dadb 1.2.7. The library's JVM tests were converted to JUnit 4 inside the agent build (handshake 9, protocol 5, SYNC 9, resumable transfer 6) and passed. Operations below ran through the agent's neighbour-ADB repair function on production digital-signage hardware with already-authorized keys. Customer names, addresses and device identifiers are omitted. Durations are end to end, including the management console's queue and poll, and are not throughput measurements.

### Legacy target: Android 4.4.4 (RK3188) from an Android 9 host — 24 December 2026

| Item | Observed |
| --- | --- |
| Target | Rockchip RK3188, Android 4.4.4 / API 19, no root, authorized ADB over TCP on a private LAN |
| Host | Agent 0.3.84 (exact RC sources) on an Amlogic S905X3 box, Android 9, armeabi-v7a build |
| Link diagnostic | `protocol 0x01000000, max payload 4096 bytes, features none announced, paced push, framed SYNC v1` |
| Probe: handshake and `getprop ro.product.model` | PASS (`rk3188`), 7 s |
| Classic shell: release and SDK, `df /data`, directory listing, focused window | PASS (`4.4.4`, `19`), 3 s |
| `pushVerified`: 3,525,228-byte file, framed SYNC v1, streamed SHA-256 read-back | PASS: `3cffd44ed281fe5e2579ddb96b6645ebbb2ef291d79c5f373f4e52aef9093603` read back, equal to the source file; 67 s |
| Cleanup: `rm`, listing confirms removal | PASS |

Not exercised on this target: independent pull, the 1/10/50 MiB set, timeout, cancellation, forced disconnect, reconnection and authorization refusal (the host key was already trusted). The host was Android 9, so this is not standalone API 19 host qualification.

### Modern targets — 24–25 December 2026

| Target | Link features | Operation | Result |
| --- | --- | --- | --- |
| Android 9, Amlogic S905X3, loopback | protocol `0x01000001`, max payload 1 MiB, `stat_v2, cmd, shell_v2` | `pushVerified` 3,525,228 bytes and shell cleanup | PASS, SHA-256 match, 13 s |
| Android 9, Amlogic S905X3, loopback | as above | Probe | PASS |
| Android 9, Rockchip (Bomaker A8), loopback | `cmd, stat_v2, shell_v2` | Probe; agent start-up handshake | PASS |
| Android 9 (API 28), Amlogic S905X3 (Vontar X3), 2 devices, loopback | `stat_v2, cmd, shell_v2` | Agent start-up handshake | PASS |
| Android 11 (API 30), Rockchip (HK1 Max), loopback | includes `abb_exec`, `sendrecv_v2_brotli` | Agent start-up handshake | PASS |
| Android 11 (API 30), X4 (2 devices) and UGOOS X4Q, loopback | includes `sendrecv_v2`, `fixed_push_mkdir` | Agent start-up handshake; APK install, 8,418,940 bytes | PASS (install not SHA-verified) |
| Android 13, loopback | — | APK install, 8,418,940 bytes | PASS (install not SHA-verified) |

Failure path observed: an Android 7.1.2 (RK3288) target with no ADB listener on port 5555 produced a clean `connect timed out` with one retry and no hang. This covers the connect-timeout path, not authorization refusal.

**What this closes:** handshake and classic shell on the exact release candidate against an API 19 target, plus SHA-256-verified 3.36 MiB pushes on API 19 and Android 9, and handshakes on the exact candidate across Android 9–13 from several vendors. The gaps this left were mostly closed the next day; see the next section. Console transcripts are retained privately because they contain customer identifiers.

## Physical qualification of the exact release candidate — 25 December 2026

All runs used the exact `f2a1fb7` sources. Desktop runs used `HardwareQualification` and `LocalAdbKeyLoader` compiled from a clean checkout with dadb 1.2.7 and Okio 3.6.0. Android runs used this repository's CI artifact `legacy-adb-android-tester` (run 48993425651, tag `v1.0.0-rc.1`, APK SHA-256 `999ad629…`, `SOURCE_COMMIT f2a1fb7` embedded). Network runs used the RemoteDroid agent with the byte-identical vendored files. The unedited runner reports are in [docs/field-reports/2026-12-25](docs/field-reports/2026-12-25/README.md).

### Android 6.0.1 legacy daemon (Allwinner, API 23, arm64-v8a)

Link: `protocol 0x01000000, max payload 4096 bytes, features none announced, paced push, framed SYNC v1`, the legacy path.

| Host | Run | Result |
| --- | --- | --- |
| Windows, Java 17, direct TCP over Wi-Fi | Full qualification: verified push with streamed read-back, independent pull and SHA-256 for 1, 10 and 50 MiB (14.8 s, 133 s, 603.8 s), cleanup proven by listing, sleep preflight, timeout closes transport, reconnect, cancellation keeps the interrupt flag, reconnect, 100 sequential shell commands | **11/11 PASS** |
| Windows, Java 17, through a local relay | Forced disconnect during a 10 MiB verified push, triggered at about 2 MiB. DROP (TCP reset on both sockets): `IOException` 28 ms after the drop. STALL (packets black-holed, sockets left open): `SocketTimeoutException` at the 45 s operation deadline, 26.5 s after the stall. In both cases the daemon left no partial file, nothing grew during the next 5 s (no write replay), and a fresh connection then completed a verified 1 MiB push. | **2/2 PASS** |
| Android tester on the device itself (API 23 host), loopback | Standard run; then 1/10/50 MiB (3.4 s, 24.1 s, 115.4 s) | **10/10 PASS**, **11/11 PASS** |

An earlier attempt through an `adb forward` over USB stopped at 852,424 acknowledged bytes when a second ADB server on the PC took over the USB device. The library failed cleanly (`Legacy SYNC DATA failed after 852424 acknowledged file bytes`). It is recorded as an environment fault, not a library result.

### Android 4.4.4 (Rockchip RK3188, API 19, no root, `ro.adb.secure=1`)

| Role | Run | Result |
| --- | --- | --- |
| **API 19 host**: Android tester on the KitKat device, target an Amlogic S905X3 box on Android 9 over a LAN | Full qualification including 1, 10 and 50 MiB with SHA-256 (50 MiB in 419.5 s), timeout, cancellation, both reconnects and 100 shell commands | **11/11 PASS** |
| API 19 host, authorization against the Android 9 daemon: no answer | `AdbUnauthorizedException` after 60,288 ms; Android closed the dialog when the connection ended | PASS (expected failure) |
| API 19 host, authorization: refused at once | `AdbUnauthorizedException` after 60,208 ms. Android 9 adbd sends nothing on refusal, so a refusal and an unanswered prompt look the same to the client. | PASS (expected failure) |
| API 19 host, authorization: approved ("Always allow") | Handshake 13.6 s including the tap, then the full suite passed; the test key was removed from the target afterwards | PASS |
| **KitKat target**, RemoteDroid agent (Android 9 host, trusted key) | `pushVerified` of 2,427,034, 7,349,920 and 19,805,994 bytes (the last in 396 s end to end, about 100 KB/s each way), each read back with a matching SHA-256 and removed | PASS |
| KitKat target, Android tester with a new key | The framework received the key each time (`UsbDebuggingManager: Received public key`), but the full-screen kiosk app kept the approval dialog from staying visible, so the key could not be approved remotely; three offers ended in `AdbUnauthorizedException` after 60–65 s | Not completed |

**Field finding: this KitKat daemon serves one TCP connection at a time.** While one connection is open, or waiting for key authorization, new connections are accepted but never read: they stay in `CLOSE_WAIT` with the 32-byte header unread and time out after 15 s. Even an already-trusted connection timed out until the 60 s authorization window ended. The two self-test runs on the KitKat device (report 06) failed this way because another ADB session was open at that moment, not because loopback is unsupported.

**Still open after this run:** a 50 MiB transfer to a KitKat target with the tester (the device's approval dialog cannot be reached remotely, and the agent path stops at its 540 s push budget, about 20 MB at this link speed), forced disconnect on KitKat hardware, the API 19 host self-test with authorization, and modern targets from more vendors.
