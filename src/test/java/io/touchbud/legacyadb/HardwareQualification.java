// SPDX-License-Identifier: Apache-2.0
package io.touchbud.legacyadb;

import dadb.AdbKeyPair;
import dadb.Dadb;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** Explicitly invoked hardware runner. Never runs as part of ordinary Maven tests. */
public final class HardwareQualification {
    private static final Duration SHELL_TIMEOUT = Duration.ofSeconds(15);
    private final String host;
    private final int port;
    private final AdbKeyPair key;
    private final boolean allowOffer;
    private final String expectedModel;
    private final PrintWriter report;
    private final int frameLimit;
    private final int transferTimeoutMinutes;
    private int failures;
    private int passes;

    private HardwareQualification(String host, int port, AdbKeyPair key, boolean allowOffer,
                                  String expectedModel, PrintWriter report, int frameLimit, int transferTimeoutMinutes) {
        this.host = host;
        this.port = port;
        this.key = key;
        this.allowOffer = allowOffer;
        this.expectedModel = expectedModel;
        this.report = report;
        this.frameLimit = frameLimit;
        this.transferTimeoutMinutes = transferTimeoutMinutes;
    }

    private Dadb connect(boolean offer) throws IOException {
        // Retry only connection establishment, before issuing any operation.
        // Never repeat a key offer or replay a file transfer.
        for (int attempt = 1; ; attempt++) {
            try {
                return LegacyAdb.create(host, port, key, offer ? 60000 : 15000, offer, null);
            } catch (java.net.SocketTimeoutException | java.net.SocketException | EOFException e) {
                if (offer || attempt >= 3) throw e;
                System.out.println("[CONNECT] transient " + e.getClass().getSimpleName()
                        + "; retry " + (attempt + 1) + "/3");
                try { Thread.sleep(1000L << (attempt - 1)); }
                catch (InterruptedException stopped) {
                    Thread.currentThread().interrupt();
                    InterruptedIOException failure = new InterruptedIOException("connection retry interrupted");
                    failure.initCause(stopped);
                    throw failure;
                }
            }
        }
    }

    @FunctionalInterface interface Check { void run() throws Exception; }
    private boolean test(String name, Check check) {
        long start = System.nanoTime();
        try {
            check.run();
            passes++;
            row(name, "PASS", start, "");
            return true;
        } catch (Exception | AssertionError e) {
            failures++;
            // Do not publish exception messages, which can contain addresses or paths.
            row(name, "FAIL", start, e.getClass().getSimpleName());
            // Detailed diagnostics stay on the local console, not in the shareable report.
            e.printStackTrace(System.err);
            return false;
        }
    }

    private void row(String name, String status, long start, String detail) {
        String line = "| " + name + " | " + status + " | "
                + TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start) + " ms | " + detail + " |";
        report.println(line);
        report.flush();
        System.out.println(line);
    }

    private static void require(boolean value) {
        if (!value) throw new AssertionError("Unexpected result");
    }

    private static String safe(String value) {
        // Keep only standard hardware metadata characters, excluding markup and line breaks.
        String sanitized = value.replaceAll("[^A-Za-z0-9 ._+()-]", "?");
        return sanitized.substring(0, Math.min(120, sanitized.length()));
    }

    private static String shell(Dadb adb, String command) throws IOException {
        var result = LegacyAdb.runWithTimeout(adb, SHELL_TIMEOUT, c -> LegacyAdb.shellResult(c, command));
        require(result.exitCode().orElse(0) == 0);
        return result.output().trim();
    }

    private static String sha(Path file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream in = Files.newInputStream(file)) {
            byte[] b = new byte[65536];
            for (int n; (n = in.read(b)) != -1;) digest.update(b, 0, n);
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private static void payload(Path file, int mib) throws IOException {
        Random random = new Random(0x4c414442L + mib);
        byte[] buffer = new byte[65536];
        try (OutputStream out = Files.newOutputStream(file)) {
            for (int i = 0; i < mib * 16; i++) {
                random.nextBytes(buffer);
                out.write(buffer);
            }
        }
    }

    private static final class TransferMeter implements LegacyAdb.TransferObserver {
        private final long total;
        private String phase;
        private long started, lastPrinted, bytes;

        TransferMeter(long total) { this.total = total; }

        @Override public synchronized void progress(String next, long count) {
            long now = System.nanoTime();
            if (!next.equals(phase)) {
                if (phase != null) finish();
                phase = next;
                started = now;
                lastPrinted = now;
                bytes = 0;
                System.out.printf("[TRANSFER] %s started%n", phase);
            }
            bytes = count;
            if (count > 0 && (now - lastPrinted >= TimeUnit.SECONDS.toNanos(2) || count == total)) {
                double seconds = Math.max(0.001, (now - started) / 1e9);
                System.out.printf(Locale.ROOT, "[TRANSFER] %s %.1f%% (%d/%d bytes) %.1f KiB/s%n",
                        phase, 100.0 * count / total, count, total, count / 1024.0 / seconds);
                lastPrinted = now;
            }
        }

        synchronized void finish() {
            if (phase == null) return;
            long ms = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);
            System.out.printf("[TRANSFER] %s completed in %d ms%n", phase, ms);
            phase = null;
        }
    }

    // Android 4.0 shells may lack the test/[ command or individual predicates.
    // Require a successful listing of the existing scratch directory, then check
    // the exact random basename, including directories and links, before writing.
    private static void requireScratchAbsent(Dadb adb, String remote) throws IOException {
        String listing = shell(adb, "ls -a /data/local/tmp && echo TOUCHBUD_LIST_OK");
        String[] lines = listing.split("\\r?\\n");
        require(lines.length > 0 && lines[lines.length - 1].equals("TOUCHBUD_LIST_OK"));
        String basename = remote.substring(remote.lastIndexOf('/') + 1);
        for (String token : listing.split("\\s+")) require(!token.equals(basename));
    }

    private void transfer(int mib) throws Exception {
        Path source = Files.createTempFile("legacy-adb-source-", ".bin");
        Path returned = null;
        boolean createdByTest = false;
        Throwable primary = null;
        String remote = "/data/local/tmp/legacy-adb-qualification-" + UUID.randomUUID() + ".bin";
        try {
            returned = Files.createTempFile("legacy-adb-returned-", ".bin");
            payload(source, mib);
            String expected = sha(source);
            try (Dadb adb = connect(false)) {
                require(shell(adb, "getprop ro.product.model").equalsIgnoreCase(expectedModel));
                // Refuse to overwrite any existing path, even though a UUID collision is unlikely.
                requireScratchAbsent(adb, remote);
                createdByTest = true;
                System.out.printf("[TRANSFER] %d MiB: push and streamed SHA-256 verification; legacy frame limit %d bytes; deadline %d min%n", mib, frameLimit, transferTimeoutMinutes);
                TransferMeter meter = new TransferMeter(Files.size(source));
                String digest = LegacyAdb.pushVerified(adb, Duration.ofMinutes(transferTimeoutMinutes),
                        source.toFile(), remote, 0600, System.currentTimeMillis(), frameLimit, meter);
                meter.finish();
                require(expected.equalsIgnoreCase(digest));
                System.out.printf("[TRANSFER] %d MiB: verified push passed; independent pull, outgoing frame limit %d bytes, deadline %d min%n", mib, frameLimit, transferTimeoutMinutes);
                LegacyAdb.pullFile(adb, Duration.ofMinutes(transferTimeoutMinutes), returned.toFile(), remote, frameLimit, meter);
                meter.finish();
                require(Files.size(source) == Files.size(returned));
                require(expected.equals(sha(returned)));
                System.out.printf("[TRANSFER] %d MiB: independent SHA-256 matched; cleanup next%n", mib);
            }
        } catch (Exception | AssertionError e) {
            primary = e;
            throw e;
        } finally {
            // Attempt all cleanup steps without masking an earlier transfer failure.
            Exception cleanup = null;
            try {
                if (createdByTest) try (Dadb adb = connect(false)) {
                    require(shell(adb, "getprop ro.product.model").equalsIgnoreCase(expectedModel));
                    // Older toolbox shells can omit or alter the echo marker.
                    // The independent directory listing below is the actual deletion proof.
                    shell(adb, "rm " + remote);
                    requireScratchAbsent(adb, remote);
                }
            } catch (Exception | AssertionError e) {
                cleanup = new IOException("Remote test-file cleanup failed", e);
            }
            try { Files.deleteIfExists(source); }
            catch (IOException e) {
                if (cleanup == null) cleanup = e;
                else cleanup.addSuppressed(e);
            }
            if (returned != null) {
                try { Files.deleteIfExists(returned); }
                catch (IOException e) {
                    if (cleanup == null) cleanup = e;
                    else cleanup.addSuppressed(e);
                }
            }
            if (cleanup != null) {
                if (primary != null) primary.addSuppressed(cleanup);
                else throw cleanup;
            }
        }
    }

    private void deadline() throws Exception {
        try (Dadb adb = connect(false)) {
            try {
                LegacyAdb.runWithTimeout(adb, Duration.ofMillis(300),
                        c -> LegacyAdb.shellResult(c, "sleep 5; echo TOO_LATE"));
                throw new AssertionError("Expected timeout");
            } catch (java.net.SocketTimeoutException expected) {
                // Verify the timed-out connection is closed, not reused.
                try {
                    LegacyAdb.runWithTimeout(adb, SHELL_TIMEOUT, c -> LegacyAdb.shellResult(c, "echo CLOSED"));
                    throw new AssertionError("Timed-out connection remained usable");
                } catch (IOException closed) { }
            }
        }
    }

    private void cancellation() throws Exception {
        try (Dadb adb = connect(false)) {
            CountDownLatch entered = new CountDownLatch(1);
            AtomicReference<Throwable> outcome = new AtomicReference<>();
            AtomicBoolean interrupted = new AtomicBoolean();
            Thread waiter = new Thread(() -> {
                try {
                    LegacyAdb.runWithTimeout(adb, Duration.ofSeconds(15), c -> {
                        entered.countDown();
                        return LegacyAdb.shellResult(c, "sleep 5; echo TOO_LATE");
                    });
                    outcome.set(new AssertionError("Operation was not cancelled"));
                } catch (Throwable e) {
                    outcome.set(e);
                    interrupted.set(Thread.currentThread().isInterrupted());
                }
            }, "hardware-cancel-check");
            waiter.setDaemon(true);
            waiter.start();
            try {
                require(entered.await(3, TimeUnit.SECONDS));
                Thread.sleep(150);
            } finally {
                waiter.interrupt();
                waiter.join(5000);
            }
            require(!waiter.isAlive());
            require(outcome.get() instanceof InterruptedIOException && interrupted.get());
        }
    }

    private int run(int[] sizes, int iterations) {
        report.println("| Test | Status | Duration | Detail |");
        report.println("| --- | --- | --- | --- |");
        AtomicReference<LegacyAdb.DeviceInfo> info = new AtomicReference<>();
        AtomicReference<String> link = new AtomicReference<>();
        boolean ready = test("Handshake, authorized connection, device identity", () -> {
            try (Dadb adb = connect(allowOffer)) {
                var details = LegacyAdb.deviceInfo(adb, SHELL_TIMEOUT);
                require(!details.model().isBlank() && !details.release().isBlank());
                require(details.model().equalsIgnoreCase(expectedModel));
                info.set(details);
                link.set(adb.toString());
                System.out.println("[LINK] " + adb);
            }
        });
        if (ready) {
            test("Classic or v2 shell output", () -> {
                try (Dadb adb = connect(false)) {
                    require(shell(adb, "echo LEGACY_ADB_OK").equals("LEGACY_ADB_OK"));
                }
            });
            boolean transfersOk = true;
            for (int size : sizes) {
                if (!test("Verified push / independent pull / SHA-256 / cleanup (" + size + " MiB)", () -> transfer(size))) {
                    transfersOk = false;
                    System.out.println("[STOP] Transfer failed; remaining hardware checks skipped. Review cleanup and device health before retrying.");
                    report.println("\nRemaining hardware checks skipped after transfer failure.\n");
                    break;
                }
            }
            if (transfersOk) {
            boolean sleep = test("Sleep command preflight", () -> {
                try (Dadb adb = connect(false)) {
                    require(shell(adb, "sleep 1 && echo SLEEP_OK").equals("SLEEP_OK"));
                }
            });
            if (sleep) {
                test("Operation timeout closes transport", this::deadline);
                test("Reconnect after timeout", () -> reconnect());
                test("Cancellation preserves interrupt flag", this::cancellation);
                test("Reconnect after cancellation", () -> reconnect());
            }
            test("Sequential shell stress (" + iterations + " commands)", () -> {
                try (Dadb adb = connect(false)) {
                    for (int i = 0; i < iterations; i++) {
                        String marker = "LEGACY_ADB_" + i;
                        require(shell(adb, "echo " + marker).equals(marker));
                    }
                }
            });
            }
        }
        report.println();
        if (info.get() != null) {
            var d = info.get();
            report.println("Manufacturer: " + safe(d.manufacturer()));
            report.println("Model: " + safe(d.model()));
            report.println("Android: " + safe(d.release()));
            report.println("SDK: " + (d.sdk().isPresent() ? d.sdk().getAsInt() : "not reported"));
            report.println("ABI: " + safe(d.abi()));
            // The library diagnostic is limited to protocol, payload and feature names.
            String diagnostic = link.get();
            if (diagnostic.startsWith("link: protocol ")) {
                report.println("Link: " + safe(diagnostic));
            }
        }
        report.println("Result: " + (failures == 0 && ready ? "PASS" : "FAIL")
                + " (" + passes + " passed, " + failures + " failed; dependent tests omitted after preflight or transfer failure)");
        report.flush();
        return failures == 0 && ready ? 0 : 1;
    }

    private void reconnect() throws Exception {
        try (Dadb adb = connect(false)) {
            require(shell(adb, "echo RECONNECTED").equals("RECONNECTED"));
        }
    }

    public static void main(String[] args) throws Exception {
        // All input is explicit. No network scan, root, installation or device configuration changes.
        if (args.length < 10 || args.length > 12) throw new IllegalArgumentException(
                "host port keyDirectory expectedModel allowOffer generateKey sizesMiB iterations commit reportPath [legacyFrameLimit] [transferTimeoutMinutes]");
        String host = args[0];
        int port = Integer.parseInt(args[1]);
        if (port < 1 || port > 65535) throw new IllegalArgumentException("Invalid port");
        Path keyDir = Path.of(args[2]);
        Path priv = keyDir.resolve("adbkey"), pub = keyDir.resolve("adbkey.pub");
        boolean offer = Boolean.parseBoolean(args[4]);
        boolean generate = Boolean.parseBoolean(args[5]);
        int[] sizes = Arrays.stream(args[6].split(",")).mapToInt(Integer::parseInt).toArray();
        int iterations = Integer.parseInt(args[7]);
        if (sizes.length == 0 || sizes.length > 10 || Arrays.stream(sizes).anyMatch(n -> n < 1 || n > 50)
                || iterations < 1 || iterations > 1000 || !args[8].matches("[0-9a-f]{40,64}"))
            throw new IllegalArgumentException("Invalid qualification configuration");
        int frameLimit = args.length >= 11 ? Integer.parseInt(args[10]) : LegacySync.DEFAULT_FRAME;
        int transferTimeoutMinutes = args.length == 12 ? Integer.parseInt(args[11]) : 10;
        if (transferTimeoutMinutes < 1 || transferTimeoutMinutes > 45)
            throw new IllegalArgumentException("Transfer timeout must be 1..45 minutes per operation");
        LegacySync.frameLimit(4096, frameLimit);
        Path reportPath = Path.of(args[9]);
        Files.createDirectories(reportPath.toAbsolutePath().getParent());
        int status = 1;
        try (PrintWriter report = new PrintWriter(Files.newBufferedWriter(reportPath,
                StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE))) {
            report.println("# Legacy ADB hardware qualification");
            report.println();
            report.println("UTC: " + Instant.now());
            report.println("Source commit: " + args[8]);
            report.println("Transport: direct TCP using LegacyAdb (not adb CLI)");
            report.println("Transfer deadline per operation: " + transferTimeoutMinutes + " minutes (verified push includes streamed readback; independent pull separate)");
            report.println("Outgoing legacy frame limit for all transfer phases: " + frameLimit + " bytes; incoming DATA sizes are daemon-controlled");
            report.println();
            try {
                if (!Files.exists(priv) && !Files.exists(pub) && generate) {
                    Files.createDirectories(keyDir);
                    AdbKeyPair.Companion.generate(priv.toFile(), pub.toFile());
                }
                if (!Files.isRegularFile(priv) || !Files.isRegularFile(pub))
                    throw new IOException("An authorized dadb key pair is required");
                AdbKeyPair key = LocalAdbKeyLoader.read(priv, pub);
                status = new HardwareQualification(host, port, key, offer, args[3], report, frameLimit, transferTimeoutMinutes).run(sizes, iterations);
            } catch (Exception e) {
                report.println("Result: FAIL (setup: " + e.getClass().getSimpleName() + ")");
                System.err.println("Setup failed: " + e.getClass().getSimpleName()
                        + ". Check key format, toolchain and authorized device connection.");
            }
        }
        System.exit(status);
    }
}
