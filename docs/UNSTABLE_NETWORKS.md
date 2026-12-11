# Resilient transfers on unstable networks

## Motivation

Field qualification over a private VPN exposed intermittent connectivity and variable latency. Android 4.4.4 completed a verified 10 MiB transfer check in 725.385 s with a 4096-byte outgoing profile; a subsequent 50 MiB attempt stopped at TCP preflight. This is not evidence that a transfer caused a network outage. Preserve existing authorization, isolate obsolete firmware on trusted networks, and never expose TCP ADB to the internet.

## Experimental opt-in APIs

- `LegacyAdb.pushVerified(adb, hardTimeout, idleTimeout, file, remotePath, mode, modifiedMs, frameLimit, observer)` and the corresponding `pullFile` overload accept a progress-sensitive idle deadline plus a fixed absolute deadline. Actual acknowledged push bytes, bytes written to a receive sink, and phase transitions refresh the idle window. Acknowledgement is not proof of durable storage. Missing progress or expiration of the hard deadline closes the connection; cancellation still preserves the caller's interrupt flag. A phase reaching 100% is not a verified success. The hard deadline for verified push includes streamed read-back. Existing overloads remain unchanged. The idle API currently requires the framed legacy path; it explicitly rejects modern paths without matching progress observations.
- `LinkResilience.reconnect(host, port, key, expectedModel, attempts)` uses an existing trusted key, never offers a new key, and retries only connection-establishment socket/EOF errors with bounded attempts and backoff (1, 2, 4 seconds). Authorization failures and unexpected models are not retried. Model matching is only an additional guard; the caller must pin the authorized target identity. Each connection uses existing connect/handshake deadlines. No arbitrary operation or partial write is replayed.
- `LinkResilience.measure(adb, samples, perProbe)` measures min/median/max end-to-end authenticated shell round-trip time with 1–10 sequential probes. This is not ICMP RTT or raw throughput. Errors surface to the caller. Transfer observers provide separately measured byte progress and throughput.
- `LinkResilience.recommendFrame(sample, qualifiedMaximum)` recommends the next transfer's outgoing profile, never a mid-stream change. The caller must supply a firmware-qualified ceiling (512/1024/2048/4096). The experimental heuristic favors the qualified ceiling at median shell latency >=80 ms, otherwise at most 1024 bytes. Negotiated payload caps still apply; incoming DATA sizing is daemon-controlled. No automatic profile probing or automatic resend occurs. This heuristic requires physical validation.

These helpers are opt-in experimental code, not a released RemoteDroid feature. CI fixtures are not a substitute for testing on authorized physical targets.

## Resumable transfers — experimental coordinator and JVM reference endpoint

Implemented: `ResumableTransfer` prepares an immutable manifest (session UUID, logical endpoint/destination IDs, full SHA-256, ordered chunk hashes), saves/loads it atomically, revalidates the local source before remote writes, checks stored chunk hashes on every resume, sends only missing or corrupt chunks, and requests an atomic verified commit. Default chunk size is 1 MiB, configurable 64 KiB–4 MiB; maximum file 50 MiB, caller-selected deadline up to 90 minutes. Progress reports verified bytes and reused/sent chunks, not final publication. Endpoint calls must honor the supplied remaining deadline. The coordinator never replays arbitrary commands or blindly appends.

`FileStagingEndpoint` is a cooperating JVM filesystem reference implementation, **not** a TCP ADB or Android endpoint. It requires a caller-owned private directory, a single trusted endpoint process with exclusive access, an explicitly allowed atomic replacement policy, and a filesystem supporting atomic moves. It checks available space, isolates UUID staging directories, rehashes stored chunks, verifies full assembly before publication and supports idempotent reconciliation when the final file matches. Explicit cleanup removes only the known session artifacts after publication. It does not claim hard interruption of blocked filesystem I/O, power-loss durability, multi-process locking, agent authentication, or automatic retention/expiry.

```java
var manifest = ResumableTransfer.prepare(source, "approved-endpoint", "poster", ResumableTransfer.DEFAULT_CHUNK);
ResumableTransfer.save(manifest, checkpoint);
// On a subsequent invocation, load the same checkpoint rather than prepare a new session.
var saved = ResumableTransfer.load(checkpoint);
var result = ResumableTransfer.upload(source, saved, endpoint, Duration.ofMinutes(90),
    (verified, total, reused, sent) -> System.out.println(verified + "/" + total));
```

Here `endpoint` must be a cooperating, authorized implementation; the reference implementation is intended for local qualification. Production Android/RemoteDroid transport, capability negotiation, identity binding, quotas across sessions, durable commit state, safe expiry and reconnect orchestration remain open. No fallback to a shell append or plain SYNC retry.

### Architecture and remaining integration

Classic SYNC v1 SEND/RECV has no portable seek/resume offset. Repeating SEND on an existing destination can truncate it; counting acknowledged bytes does not guarantee durable storage. Do not retry an interrupted write against a live destination or append blindly.

1. Negotiate a separate, explicitly supported staging/assembly capability with a cooperating endpoint. Do not assume BusyBox, sha256sum, atomic rename, fsync, sufficient storage, or a specific filesystem on old firmware. Otherwise offer the current verified transfer with explicit restart.
2. Create an isolated per-transfer staging directory using a collision-resistant session identifier; restrict permissions. Pin the authorized endpoint and target identity. Record a manifest with file size, full SHA-256, chunk sizes, ordered chunk digests and expiry. Verify local source identity on each resume.
3. Upload individually addressed, bounded temporary chunks; verify each by read-back SHA-256 before marking it complete. Persist the checkpoint atomically on the controlling side. Never trust a stale checkpoint alone: revalidate existing remote chunks after reconnect, retransmit only missing or mismatched chunks in the same session.
4. Assemble into a separate temporary file in the destination filesystem, verify size and full SHA-256, then publish using a separately confirmed atomic replacement capability and explicit overwrite policy. If unsupported, fail closed without modifying the live destination. Keep the existing destination until commit succeeds.
5. Check free space and quotas before staging. Clean up only the exact session-owned artifacts after success or explicit abandonment, with bounded retention. Preserve recoverable staged chunks on transient failure. Never remove unrelated files. Avoid storing secrets or customer data in shareable reports.
6. Limit reconnect attempts, idle and absolute deadlines and total bytes, honor cancellation, and report exact outcomes: staged, verified, committed, cleanup pending, or failed. Reconnect is not permission to replay shell commands.

## Qualification gates

- Loopback tests: stalled idle timeout, progressing transfer exceeding idle window, hard deadline despite progress, cancellation, connection closure, authorized reconnect and refusal/no key offer, invalid model, bounded backoff, measured probes and qualified profile selection.
- Physical: repeat 1/10/50 MiB on API 19 and API 23; test modern candidate separately. Simulate loss, jitter and disconnect on a controlled test network (not production displays); verify no partial publication. Compare qualified profiles with repeated runs under similar conditions.
- Resume: test interruption after any chunk, changed source, corrupt or missing checkpoint, wrong endpoint, insufficient storage, unsupported assembly, commit interruption, and cleanup. No production rollout before these pass.
- RemoteDroid: integrate only after library qualification; expose progress, stalled/offline distinction, reconnect state and verification status. Keep tenant authorization, approved endpoints and credentials isolated.

No security update is provided for old Android itself.
