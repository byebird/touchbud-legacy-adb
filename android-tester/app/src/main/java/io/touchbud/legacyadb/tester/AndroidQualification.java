// SPDX-License-Identifier: Apache-2.0
package io.touchbud.legacyadb.tester;

import io.touchbud.legacyadb.LegacyAdb;
import android.util.Log;

import dadb.AdbKeyPair;
import dadb.Dadb;
import java.io.*;
import java.security.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.Consumer;

/** Android adaptation of the desktop qualification harness; the adapter itself is shared source. */
public final class AndroidQualification {
    private static final Duration SHELL_TIMEOUT = Duration.ofSeconds(15);
    private final String host;
    private final int port;
    private final AdbKeyPair key;
    private final boolean allowOffer;
    private final String expectedModel;
    private final PrintWriter report;
    private final File cache;
    private final Consumer<String> progress;
    private final int frameLimit;
    private boolean daemonChanged;
    private int failures;
    private int passes;

    AndroidQualification(String host, int port, AdbKeyPair key, boolean allowOffer,
                                  String expectedModel, PrintWriter report, File cache, Consumer<String> progress, int frameLimit) {
        this.host = host;
        this.port = port;
        this.key = key;
        this.allowOffer = allowOffer;
        this.expectedModel = expectedModel;
        this.report = report;
        this.cache = cache;
        this.progress = progress;
        this.frameLimit = frameLimit;
    }

    private Dadb connect(boolean offer) throws IOException {
        try {
            return LegacyAdb.create(host, port, key, offer ? 60000 : 15000, offer, null);
        } catch (java.net.SocketTimeoutException first) {
            // Retry a transient transport timeout once, never an authorization prompt
            // or rejection. The first socket is already closed by the adapter.
            if (offer || Thread.currentThread().isInterrupted()) throw first;
            Log.w("LegacyAdbTester", "Connection timeout; one fresh connection attempt", first);
            report.println("Diagnostic: transient connection timeout; one retry (no key offer).");
            report.flush();
            try {
                return LegacyAdb.create(host, port, key, 15000, false, null);
            } catch (IOException second) {
                second.addSuppressed(first);
                throw second;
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
            Log.e("LegacyAdbTester", "Check failed: " + name, e);
            return false;
        }
    }

    private void row(String name, String status, long start, String detail) {
        String line = "| " + name + " | " + status + " | "
                + TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start) + " ms | " + detail + " |";
        report.println(line);
        report.flush();
        progress.accept(line);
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

    private static String sha(File file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream in = new FileInputStream(file)) {
            byte[] b = new byte[65536];
            for (int n; (n = in.read(b)) != -1;) digest.update(b, 0, n);
        }
        return okio.ByteString.of(digest.digest()).hex();
    }

    private static void payload(File file, int mib) throws IOException {
        Random random = new Random(0x4c414442L + mib);
        byte[] buffer = new byte[65536];
        try (OutputStream out = new FileOutputStream(file)) {
            for (int i = 0; i < mib * 16; i++) {
                random.nextBytes(buffer);
                out.write(buffer);
            }
        }
    }

    private void transfer(int mib, int mode, boolean shortName) throws Exception {
        File source = File.createTempFile("legacy-adb-source-", ".bin", cache);
        File returned = null;
        boolean createdByTest = false;
        Throwable primary = null;
        String beforeDaemon = null;
        String nonce = UUID.randomUUID().toString();
        String remote = "/data/local/tmp/" + (shortName
                ? "tbq-" + nonce.replace("-", "").substring(0, 20)
                : "legacy-adb-qualification-" + nonce) + ".bin";
        try {
            returned = File.createTempFile("legacy-adb-returned-", ".bin", cache);
            payload(source, mib);
            String expected = sha(source);
            try (Dadb adb = connect(false)) {
                require(shell(adb, "getprop ro.product.model").equalsIgnoreCase(expectedModel));
                beforeDaemon = daemonPid(adb);
                // Refuse to overwrite any existing path, even though a UUID collision is unlikely.
                require(shell(adb, "if [ -e " + remote + " ]; then echo EXISTS; else echo FREE; fi").equals("FREE"));
                createdByTest = true;
                String digest = LegacyAdb.pushVerified(adb, Duration.ofMinutes(10),
                        source, remote, mode, System.currentTimeMillis(), frameLimit);
                require(expected.equalsIgnoreCase(digest));
                File destination = returned;
                LegacyAdb.runWithTimeout(adb, Duration.ofMinutes(10), c -> {
                    c.pull(destination, remote);
                    return null;
                });
                require(source.length() == returned.length());
                require(expected.equals(sha(returned)));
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
                    String afterDaemon = daemonPid(adb);
                    if (beforeDaemon != null && afterDaemon != null && !beforeDaemon.equals(afterDaemon)) {
                        daemonChanged = true;
                        report.println("Diagnostic: adbd PID changed during transfer; further tests stopped.");
                        report.flush();
                        progress.accept("adbd restarted; stopping tests after cleanup.");
                    } else if (beforeDaemon == null || afterDaemon == null) {
                        report.println("Diagnostic: adbd process identity unavailable.");
                    }
                    require(shell(adb, "rm -f " + remote + " && if [ -e " + remote
                            + " ]; then echo PRESENT; else echo CLEAN; fi").equals("CLEAN"));
                }
            } catch (Exception | AssertionError e) {
                cleanup = new IOException("Remote test-file cleanup failed", e);
            }
            try { deleteLocal(source); }
            catch (IOException e) {
                if (cleanup == null) cleanup = e;
                else cleanup.addSuppressed(e);
            }
            if (returned != null) {
                try { deleteLocal(returned); }
                catch (IOException e) {
                    if (cleanup == null) cleanup = e;
                    else cleanup.addSuppressed(e);
                }
            }
            if (daemonChanged && primary == null && cleanup == null) {
                cleanup = new IOException("adbd changed during transfer");
            }
            if (cleanup != null) {
                if (primary != null) primary.addSuppressed(cleanup);
                else throw cleanup;
            }
        }
    }

    private static String daemonPid(Dadb adb) throws IOException {
        // Old toolbox and modern toybox both report PID as the second column.
        for (String line : shell(adb, "ps").split("\\r?\\n")) {
            String[] fields = line.trim().split("\\s+");
            if (fields.length < 2) continue;
            String name = fields[fields.length - 1];
            if (("adbd".equals(name) || name.endsWith("/adbd")) && fields[1].matches("[0-9]+"))
                return fields[1];
        }
        return null;
    }

    private static void deleteLocal(File file) throws IOException {
        if (file.exists() && !file.delete() && file.exists()) throw new IOException("Local test-file cleanup failed");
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

    int run(int[] sizes, int iterations) {
        report.println("| Test | Status | Duration | Detail |");
        report.println("| --- | --- | --- | --- |");
        AtomicReference<LegacyAdb.DeviceInfo> info = new AtomicReference<>();
        AtomicReference<String> link = new AtomicReference<>();
        boolean ready = test("Handshake, authorized connection, device identity", () -> {
            try (Dadb adb = connect(allowOffer)) {
                var details = LegacyAdb.deviceInfo(adb, SHELL_TIMEOUT);
                require(!details.model().trim().isEmpty() && !details.release().trim().isEmpty());
                require(details.model().equalsIgnoreCase(expectedModel));
                info.set(details);
                link.set(adb.toString());
            }
        });
        if (ready) {
            test("Classic or v2 shell output", () -> {
                try (Dadb adb = connect(false)) {
                    require(shell(adb, "echo LEGACY_ADB_OK").equals("LEGACY_ADB_OK"));
                }
            });
            boolean classic = link.get().contains("paced push");
            report.println("Diagnostic: selected legacy frame limit " + frameLimit + " bytes including header.");
            boolean transferFailed = false;
            for (int size : sizes) {
                if (transferFailed || daemonChanged) {
                    row("Verified transfer (" + size + " MiB)", "SKIP", System.nanoTime(), "previous transfer failed");
                    continue;
                }
                boolean passed = test("Verified push / independent pull / SHA-256 / cleanup (" + size + " MiB)",
                        () -> transfer(size, 0600, classic));
                transferFailed = !passed;
            }
            // Never run an automatic frame-size sweep against a daemon that
            // may restart. A separate operator-selected run is required.
            if (!daemonChanged) {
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
            } else {
                report.println("SKIP: remaining shell/timeout/cancellation checks after observed adbd restart.");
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
        String result = "Result: " + (failures == 0 && ready ? "PASS" : "FAIL")
                + " (" + passes + " passed, " + failures + " failed; dependent tests may be skipped after preflight or transfer failure)";
        report.println(result);
        progress.accept(result);
        report.flush();
        return failures == 0 && ready ? 0 : 1;
    }

    private void reconnect() throws Exception {
        try (Dadb adb = connect(false)) {
            require(shell(adb, "echo RECONNECTED").equals("RECONNECTED"));
        }
    }

}
