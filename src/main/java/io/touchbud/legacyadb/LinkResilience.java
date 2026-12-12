// SPDX-License-Identifier: Apache-2.0
package io.touchbud.legacyadb;

import dadb.AdbKeyPair;
import dadb.Dadb;
import java.io.EOFException;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.time.Duration;
import java.util.Arrays;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

/** Opt-in helpers for an explicitly authorized target. Never replays a write. */
public final class LinkResilience {
    private LinkResilience() {}

    /**
     * Reopen a connection with an already trusted key and check its model.
     * Only transport failures during connection establishment are retried.
     * No key offer, network scan, or replay of an interrupted operation.
     * The model check is an additional guard, not a unique device identity.
     */
    public static Dadb reconnect(String host, int port, AdbKeyPair key, String expectedModel,
                                 int attempts) throws IOException {
        Objects.requireNonNull(key, "key");
        if (expectedModel == null || expectedModel.trim().isEmpty() || attempts < 1 || attempts > 4)
            throw new IllegalArgumentException("expected model and 1..4 attempts required");
        Dadb adb = null;
        for (int i = 0; i < attempts; i++) {
            if (Thread.currentThread().isInterrupted())
                throw new InterruptedIOException("reconnect interrupted");
            try {
                adb = LegacyAdb.create(host, port, key, 15000, false, null);
                break;
            } catch (SocketTimeoutException | SocketException | EOFException e) {
                if (i == attempts - 1) throw e;
                try { Thread.sleep(1000L << i); }
                catch (InterruptedException stopped) {
                    Thread.currentThread().interrupt();
                    InterruptedIOException failure = new InterruptedIOException("reconnect interrupted");
                    failure.initCause(stopped);
                    throw failure;
                }
            }
        }
        if (adb == null) throw new IOException("No connection");
        boolean accepted = false;
        try {
            var info = LegacyAdb.deviceInfo(adb, Duration.ofSeconds(15));
            if (!expectedModel.equalsIgnoreCase(info.model()))
                throw new IOException("Unexpected device model");
            accepted = true;
            return adb;
        } finally {
            if (!accepted) {
                try { adb.close(); }
                catch (Exception ignored) { /* preserve the original validation failure */ }
            }
        }
    }

    /** End-to-end ADB shell round trip, not ICMP RTT or raw bandwidth. */
    public record LinkSample(long minMs, long medianMs, long maxMs, int samples) {}

    /** Read-only authenticated probes. Failure is surfaced, not silently retried. */
    public static LinkSample measure(Dadb adb, int samples, Duration perProbe) throws IOException {
        if (samples < 1 || samples > 10) throw new IllegalArgumentException("1..10 samples required");
        long[] times = new long[samples];
        for (int i = 0; i < samples; i++) {
            long start = System.nanoTime();
            var response = LegacyAdb.runWithTimeout(adb, perProbe,
                    c -> LegacyAdb.shellResult(c, "echo LEGACY_ADB_LINK_OK"));
            if (response.exitCode().orElse(0) != 0 || !response.output().trim().equals("LEGACY_ADB_LINK_OK"))
                throw new IOException("Unexpected probe response");
            times[i] = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
        }
        Arrays.sort(times);
        return new LinkSample(times[0], times[(samples - 1) / 2], times[samples - 1], samples);
    }

    /**
     * Choose a profile for the NEXT transfer, never during an in-flight SYNC.
     * The caller must supply a maximum profile already qualified for this firmware.
     * Larger qualified frames can reduce round trips; jitter and slow responses
     * are not by themselves proof that a firmware supports larger packets.
     * This conservative heuristic is experimental, not a throughput guarantee.
     */
    public static int recommendFrame(LinkSample sample, int qualifiedMaximum) {
        Objects.requireNonNull(sample, "sample");
        if (qualifiedMaximum != 512 && qualifiedMaximum != 1024
                && qualifiedMaximum != 2048 && qualifiedMaximum != 4096)
            throw new IllegalArgumentException("invalid qualified maximum");
        if (sample.samples() < 1 || sample.minMs() < 0 || sample.medianMs() < sample.minMs()
                || sample.maxMs() < sample.medianMs())
            throw new IllegalArgumentException("invalid link sample");
        return sample.medianMs() >= 80 ? qualifiedMaximum : Math.min(1024, qualifiedMaximum);
    }
}
