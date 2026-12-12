// SPDX-License-Identifier: Apache-2.0
package io.touchbud.legacyadb;

import java.util.logging.Logger;

import java.io.File;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.Charset;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

import dadb.AdbConnection;
import dadb.AdbKeyPair;
import dadb.AdbMessage;
import dadb.AdbMessageQueue;
import dadb.AdbReader;
import dadb.AdbShellResponse;
import dadb.AdbShellStream;
import dadb.AdbStream;
import dadb.AdbStreamClosed;
import dadb.AdbStreamImpl;
import dadb.AdbSyncStream;
import dadb.AdbWriter;
import dadb.Constants;
import dadb.Dadb;

import okio.Buffer;
import okio.BufferedSink;
import okio.BufferedSource;
import okio.ByteString;
import okio.HashingSink;
import okio.HashingSource;
import okio.Okio;
import okio.Sink;
import okio.Timeout;

/**
 * A compatibility adapter for dadb 1.2.7. It supports authorized TCP ADB
 * connections to devices that predate feature negotiation and shell v2.
 * This class uses dadb internal ABI symbols; do not upgrade the dependency
 * without running compatibility tests.
 */
public final class LegacyAdb {

    private LegacyAdb() { }

    private static final int CONNECT_TIMEOUT_MS = 5000;
    private static final int CONNECT_RETRY_TIMEOUT_MS = 10000;

    private static final int HANDSHAKE_TIMEOUT_MS = 15000;

    private static final Charset UTF_8 = Charset.forName("UTF-8");
    private static final Pattern GETPROP_LINE = Pattern.compile("^\\[([^\\]]+)]\\s*:\\s*\\[(.*)]$");

    private static final Logger LOG = Logger.getLogger(LegacyAdb.class.getName());

    private static final Bridges BRIDGES = Bridges.resolve();

    private static final class Bridges {
        final Method adbWriter, localId, remoteId;
        final Field messageQueue;

        private Bridges(Method adbWriter, Method localId, Method remoteId, Field messageQueue) {
            this.adbWriter = adbWriter; this.localId = localId;
            this.remoteId = remoteId;   this.messageQueue = messageQueue;
        }

        static Bridges resolve() {
            try {
                return new Bridges(one("access$getAdbWriter$p", AdbStreamImpl.class),
                                   one("access$getLocalId$p", AdbStreamImpl.class),
                                   one("access$getRemoteId$p", AdbStreamImpl.class),
                                   queueField());
            } catch (Throwable t) {
                LOG.warning("dadb legacy-pacing ABI unavailable; legacy pushes will fail safely: " + t);
                return null;
            }
        }

        private static Field queueField() throws NoSuchFieldException {
            Field field = AdbStreamImpl.class.getDeclaredField("messageQueue");
            field.setAccessible(true);
            return field;
        }

        private static Method one(String name, Class<?>... args) throws NoSuchMethodException {
            Method m = AdbStreamImpl.class.getDeclaredMethod(name, args);
            m.setAccessible(true);
            return m;
        }
    }

    /**
     * Open an authorized ADB connection, offering the caller's public key if needed.
     * The remote device must already have TCP ADB enabled, and must accept the key.
     */
    public static Dadb create(String host, int port, AdbKeyPair keyPair) throws IOException {
        return create(host, port, keyPair, HANDSHAKE_TIMEOUT_MS, true, null);
    }

    @FunctionalInterface
    public interface Operation<T> {
        T run(Dadb adb) throws IOException;
    }

    /**
     * For classic shell, output may contain both stdout and stderr, errorOutput is
     * empty and exitCode is absent. Shell v2 supplies separate streams and a real exit code.
     */
    public record ShellResult(String output, String errorOutput, OptionalInt exitCode) { }

    /** Run a command without representing an unavailable exit status as success. */
    public static ShellResult shellResult(Dadb adb, String command) throws IOException {
        Objects.requireNonNull(adb, "adb");
        AdbShellResponse response = adb.shell(command);
        OptionalInt exitCode = adb.supportsFeature("shell_v2")
                ? OptionalInt.of(response.getExitCode() & 0xff)
                : OptionalInt.empty();
        return new ShellResult(response.getOutput(), response.getErrorOutput(), exitCode);
    }

    /** Android properties reported by the device. Missing text fields are empty. */
    public record DeviceInfo(String manufacturer, String model, String release, OptionalInt sdk, String abi) { }

    /** Read standard Android properties with the same deadline on classic shell and shell v2. */
    public static DeviceInfo deviceInfo(Dadb adb, Duration timeout) throws IOException {
        return runWithTimeout(adb, timeout, connection -> {
            ShellResult result = shellResult(connection, "getprop");
            if (result.exitCode().orElse(0) != 0) throw new IOException("Android getprop failed");
            Map<String, String> properties = new HashMap<>();
            for (String line : result.output().split("\\r\\n|\\n|\\r")) {
                var match = GETPROP_LINE.matcher(line);
                if (match.matches()) properties.put(match.group(1), match.group(2).trim());
            }
            String manufacturer = properties.getOrDefault("ro.product.manufacturer", "");
            String model = properties.getOrDefault("ro.product.model", "");
            String release = properties.getOrDefault("ro.build.version.release", "");
            String abi = properties.getOrDefault("ro.product.cpu.abi", "");
            OptionalInt sdk = OptionalInt.empty();
            try {
                int value = Integer.parseInt(properties.getOrDefault("ro.build.version.sdk", ""));
                if (value > 0) sdk = OptionalInt.of(value);
            } catch (NumberFormatException ignored) {
                // Recovery and older firmware may omit the SDK number.
            }
            if (manufacturer.isEmpty() && model.isEmpty() && release.isEmpty() && abi.isEmpty() && !sdk.isPresent()) {
                throw new IOException("The device did not report standard Android properties");
            }
            return new DeviceInfo(manufacturer, model, release, sdk, abi);
        });
    }

    /**
     * Push a file and verify its SHA-256 by streaming it back from the device
     * under the same deadline. Returns the verified digest in hexadecimal.
     * The destination must be readable. A failed verification can leave the destination changed.
     */
    public static String pushVerified(Dadb adb, Duration timeout, File source, String remotePath,
                                      int mode, long lastModifiedMs) throws IOException {
        return pushVerified(adb, timeout, source, remotePath, mode, lastModifiedMs, LegacySync.DEFAULT_FRAME);
    }

    /** Select a maximum complete SYNC record size on legacy targets only.
     * Modern transfers continue to use the pinned dadb path.
     */
    public static String pushVerified(Dadb adb, Duration timeout, File source, String remotePath,
                                      int mode, long lastModifiedMs, int legacyFrameLimit) throws IOException {
        return pushVerified(adb, timeout, source, remotePath, mode, lastModifiedMs, legacyFrameLimit, (phase, bytes) -> {});
    }

    /** Legacy DATA progress is acknowledged on push and written to the sink on pull.
     * Modern transfers report phase boundaries only. The observer runs on the operation
     * thread; keep it fast and nonblocking. A full byte count alone is not final success.
     */
    @FunctionalInterface public interface TransferObserver {
        void progress(String phase, long bytes);
    }

    public static String pushVerified(Dadb adb, Duration timeout, File source, String remotePath,
                                      int mode, long lastModifiedMs, int legacyFrameLimit,
                                      TransferObserver observer) throws IOException {
        return pushVerified(adb, timeout, null, source, remotePath, mode, lastModifiedMs, legacyFrameLimit, observer);
    }

    /** Opt-in idle deadline for framed legacy SYNC, in addition to the absolute deadline.
     * Only actual acknowledged/received file bytes or a new phase refresh the idle clock.
     * Modern transports do not expose this progress; use the existing hard-deadline API.
     */
    public static String pushVerified(Dadb adb, Duration timeout, Duration idleTimeout, File source, String remotePath,
                                      int mode, long lastModifiedMs, int legacyFrameLimit,
                                      TransferObserver observer) throws IOException {
        LegacySync.frameLimit(4096, legacyFrameLimit);
        Objects.requireNonNull(observer, "observer");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(remotePath, "remotePath");
        // dadb 1.2.7 writes path lengths as character counts before sending UTF-8 bytes.
        if (remotePath.trim().isEmpty() || !isPrintableAscii(remotePath)) {
            throw new IllegalArgumentException("verified transfer requires a non-blank printable ASCII path");
        }
        return runTransfer(adb, timeout, idleTimeout, observer, (connection, progress) -> {
            ByteString sent;
            progress.progress("PUSH", 0);
            try (HashingSource hashing = HashingSource.sha256(Okio.source(source))) {
                if (connection instanceof LegacyDadb client && client.pacedPush) {
                    client.pushLegacy(hashing, remotePath, mode, lastModifiedMs, legacyFrameLimit, n -> progress.progress("PUSH", n));
                } else {
                    connection.push(hashing, remotePath, mode, lastModifiedMs);
                }
                sent = hashing.hash();
            }
            progress.progress("VERIFY_PULL", 0);
            try (HashingSink hashing = HashingSink.sha256(Okio.blackhole())) {
                if (connection instanceof LegacyDadb client && client.pacedPush) {
                    client.pullLegacy(hashing, remotePath, legacyFrameLimit, n -> progress.progress("VERIFY_PULL", n));
                } else {
                    connection.pull(hashing, remotePath);
                }
                if (!sent.equals(hashing.hash())) {
                    throw new IOException("Uploaded file did not match its SHA-256 on read-back");
                }
            }
            return sent.hex();
        });
    }

    /** Independent pull with explicit outgoing legacy SYNC frame limit and byte progress.
     * Incoming DATA record sizes remain controlled by the daemon.
     */
    public static void pullFile(Dadb adb, Duration timeout, File destination, String remotePath,
                                int legacyFrameLimit, TransferObserver observer) throws IOException {
        pullFile(adb, timeout, null, destination, remotePath, legacyFrameLimit, observer);
    }

    public static void pullFile(Dadb adb, Duration timeout, Duration idleTimeout, File destination, String remotePath,
                                int legacyFrameLimit, TransferObserver observer) throws IOException {
        LegacySync.frameLimit(4096, legacyFrameLimit);
        Objects.requireNonNull(observer, "observer");
        Objects.requireNonNull(destination, "destination");
        if (remotePath == null || remotePath.trim().isEmpty() || !isPrintableAscii(remotePath))
            throw new IllegalArgumentException("pull requires a non-blank printable ASCII path");
        runTransfer(adb, timeout, idleTimeout, observer, (connection, progress) -> {
            progress.progress("INDEPENDENT_PULL", 0);
            try (Sink sink = Okio.sink(destination)) {
                if (connection instanceof LegacyDadb client && client.pacedPush) {
                    client.pullLegacy(sink, remotePath, legacyFrameLimit,
                            n -> progress.progress("INDEPENDENT_PULL", n));
                } else {
                    connection.pull(sink, remotePath);
                }
            }
            return null;
        });
    }

    @FunctionalInterface private interface ObservedOperation<T> {
        T run(Dadb adb, TransferObserver observer) throws IOException;
    }

    private static long positiveNanos(Duration duration) {
        Objects.requireNonNull(duration, "duration");
        if (duration.isZero() || duration.isNegative()) throw new IllegalArgumentException("deadline must be positive");
        try { return duration.toNanos(); }
        catch (ArithmeticException overflow) { return Long.MAX_VALUE; }
    }

    private static <T> T runTransfer(Dadb adb, Duration hard, Duration idle, TransferObserver observer,
                                     ObservedOperation<T> operation) throws IOException {
        if (idle == null) return runWithTimeout(adb, hard, c -> operation.run(c, observer));
        long hardNanos = positiveNanos(hard), idleNanos = positiveNanos(idle);
        if (idleNanos > hardNanos) throw new IllegalArgumentException("idle deadline exceeds absolute deadline");
        if (!(adb instanceof LegacyDadb client) || !client.pacedPush)
            throw new IllegalArgumentException("idle deadline requires framed legacy SYNC progress");
        AtomicLong lastProgress = new AtomicLong(System.nanoTime());
        return client.runWithTimeout(hardNanos, idleNanos, lastProgress, c -> {
            // Callbacks are serialized on this operation thread.
            TransferObserver tracked = new TransferObserver() {
                private String phase;
                private long bytes;
                @Override public void progress(String next, long count) {
                    if (!next.equals(phase) || count > bytes) {
                        phase = next;
                        bytes = count;
                        lastProgress.set(System.nanoTime());
                    }
                    observer.progress(next, count);
                }
            };
            return operation.run(c, tracked);
        });
    }

    private static boolean isPrintableAscii(String text) {
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch < 32 || ch > 126) return false;
        }
        return true;
    }

    /**
     * Run a complete operation on a connection from {@link #create(String, int, AdbKeyPair)}.
     * Use the connection exclusively until this call returns. If the deadline expires or
     * the waiting thread is interrupted, the TCP connection is closed and must be replaced.
     * Open and consume any streams inside the operation, before returning.
     *
     * @throws SocketTimeoutException if the operation exceeds the timeout
     * @throws InterruptedIOException if the waiting thread is interrupted
     */
    public static <T> T runWithTimeout(Dadb adb, Duration timeout, Operation<T> operation) throws IOException {
        Objects.requireNonNull(timeout, "timeout");
        Objects.requireNonNull(operation, "operation");
        if (timeout.isNegative() || timeout.isZero()) {
            throw new IllegalArgumentException("operation timeout must be positive");
        }
        if (!(adb instanceof LegacyDadb client)) {
            throw new IllegalArgumentException("connection must come from LegacyAdb.create");
        }
        long nanos;
        try { nanos = timeout.toNanos(); }
        catch (ArithmeticException overflow) { nanos = Long.MAX_VALUE; }
        return client.runWithTimeout(nanos, operation);
    }

    /** The remote ADB daemon did not accept the caller's authentication key. */
    public static final class AdbUnauthorizedException extends IOException {
        private static final long serialVersionUID = 1L;

        AdbUnauthorizedException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    /**
     * Open an authorized ADB connection with configurable authorization-prompt handling.
     * @param host target hostname or address
     * @param port target ADB TCP port
     * @param keyPair ADB key pair; required if the peer demands authorization
     * @param promptTimeoutMs positive timeout for the device's key approval prompt
     * @param offerPublicKey whether to offer the key when it is not already trusted
     * @param keyOffered optional flag set once a public key is offered
     */
    public static Dadb create(String host, int port, AdbKeyPair keyPair, int promptTimeoutMs,
                              boolean offerPublicKey, AtomicBoolean keyOffered) throws IOException {
        if (promptTimeoutMs <= 0) throw new IllegalArgumentException("prompt timeout must be positive");
        Socket socket = connect(host, port);
        try {
            socket.setSoTimeout(HANDSHAKE_TIMEOUT_MS);
            LegacyDadb dadb = handshake(
                    new AdbReader(Okio.source(socket)), new AdbWriter(Okio.sink(socket)),
                    keyPair, socket, promptTimeoutMs, offerPublicKey, keyOffered);
            socket.setSoTimeout(0);
            return dadb;
        } catch (IOException e) {
            closeQuietly(socket);
            throw e;
        } catch (RuntimeException e) {
            closeQuietly(socket);
            throw e;
        }
    }

    private static Socket connect(String host, int port) throws IOException {
        InetSocketAddress address = new InetSocketAddress(host, port);
        Socket socket = new Socket();
        try {
            socket.connect(address, CONNECT_TIMEOUT_MS);
            return socket;
        } catch (SocketTimeoutException first) {
            closeQuietly(socket);
            LOG.info("adb: connection did not answer in "
                    + CONNECT_TIMEOUT_MS + "ms - trying once more");
        } catch (IOException first) {
            closeQuietly(socket);
            throw first;
        }

        Socket retry = new Socket();
        try {
            retry.connect(address, CONNECT_RETRY_TIMEOUT_MS);
            return retry;
        } catch (IOException e) {
            closeQuietly(retry);
            throw e;
        }
    }

    private static LegacyDadb handshake(AdbReader reader, AdbWriter writer,
                                        AdbKeyPair keyPair, Socket socket, int promptTimeoutMs,
                                        boolean offerPublicKey, AtomicBoolean keyOffered)
            throws IOException {
        writer.writeConnect();
        AdbMessage message = reader.readMessage();

        if (message.getCommand() == Constants.CMD_AUTH) {
            if (keyPair == null) throw new IOException("the target wants authorisation, we have no key");
            if (message.getArg0() != Constants.AUTH_TYPE_TOKEN)
                throw new IOException("unsupported auth type: " + message.getArg0());
            writer.writeAuth(Constants.AUTH_TYPE_SIGNATURE, keyPair.signPayload$dadb(message));
            message = reader.readMessage();

            if (message.getCommand() == Constants.CMD_AUTH) {
                if (!offerPublicKey)
                    throw new AdbUnauthorizedException("the device does not trust this key yet", null);
                writer.writeAuth(Constants.AUTH_TYPE_RSA_PUBLIC, keyPair.getPublicKeyBytes$dadb());
                if (keyOffered != null) keyOffered.set(true);

                socket.setSoTimeout(promptTimeoutMs);
                try {
                    message = reader.readMessage();
                } catch (Exception e) {

                    if (e instanceof IOException)
                        throw new AdbUnauthorizedException(
                                e.getMessage() != null ? e.getMessage() : e.toString(), e);
                    throw e;
                }
                if (message.getCommand() != Constants.CMD_CNXN)
                    throw new AdbUnauthorizedException("connection refused: " + message, null);
            }
        }
        if (message.getCommand() != Constants.CMD_CNXN)
            throw new IOException("connection refused: " + message);

        String banner = new String(message.getPayload(), UTF_8);
        Set<String> features = parseFeatures(banner);

        int version = message.getArg0();
        int maxPayloadSize = LegacyProtocol.requireMaxPayload(message.getArg1());
        return new LegacyDadb(
                new AdbConnection(reader, writer, socket, features, version, maxPayloadSize),
                socket, version, maxPayloadSize, features);
    }

    static Set<String> parseFeatures(String banner) {
        return LegacyProtocol.parseFeatures(banner);
    }

    private static void closeQuietly(AutoCloseable c) {
        try { c.close(); } catch (Exception ignored) { }
    }

    private static final class LegacyDadb implements Dadb {

        private final AdbConnection connection;
        private final Socket socket;
        private final AtomicBoolean operationRunning = new AtomicBoolean();

        private final boolean shellV2;

        private final boolean pacedPush;

        private final int version;
        private final int maxPayloadSize;
        private final Set<String> features;

        LegacyDadb(AdbConnection connection, Socket socket, int version, int maxPayloadSize, Set<String> features) {
            this.connection = connection;
            this.socket = socket;
            this.version = version;
            this.maxPayloadSize = maxPayloadSize;
            this.features = features;
            this.shellV2 = features.contains("shell_v2");
            // Some daemons advertise features but still use a small transport buffer.
            // Checksum-required protocol peers can advertise shell_v2 and large payloads.
            // Use exact-length framed SYNC for those peers as well; modern checksum-optional peers keep dadb.
            this.pacedPush = Integer.compareUnsigned(version, 0x01000001) < 0
                    || features.isEmpty() || maxPayloadSize <= 4096;
        }

        private <T> T runWithTimeout(long timeoutNanos, Operation<T> operation) throws IOException {
            return runWithTimeout(timeoutNanos, 0, null, operation);
        }

        private <T> T runWithTimeout(long timeoutNanos, long idleNanos, AtomicLong lastProgress,
                                     Operation<T> operation) throws IOException {
            if (Thread.currentThread().isInterrupted()) {
                throw new InterruptedIOException("ADB operation interrupted before starting");
            }
            if (!operationRunning.compareAndSet(false, true)) {
                throw new IllegalStateException("another timed ADB operation is running");
            }
            try {
                if (socket.isClosed()) throw new IOException("ADB connection is closed");
                FutureTask<T> task = new FutureTask<>(() -> operation.run(this));
                Thread worker = new Thread(task, "legacy-adb-operation");
                worker.setDaemon(true);
                long started = System.nanoTime();
                if (lastProgress != null) lastProgress.set(started);
                worker.start();
                try {
                    while (true) {
                        long now = System.nanoTime();
                        long hardLeft = timeoutNanos - (now - started);
                        long idleLeft = lastProgress == null ? Long.MAX_VALUE : idleNanos - (now - lastProgress.get());
                        long remaining = Math.min(hardLeft, idleLeft);
                        if (remaining <= 0) {
                            if (task.isDone()) return task.get();
                            throw new TimeoutException(hardLeft <= 0 ? "absolute deadline" : "no transfer progress");
                        }
                        try { return task.get(remaining, TimeUnit.NANOSECONDS); }
                        catch (TimeoutException expired) {
                            // Acknowledgements may have moved the idle deadline during this wait.
                            // Recompute both deadlines; the absolute deadline never moves.
                        }
                    }
                } catch (TimeoutException cause) {
                    closeQuietly(socket);
                    task.cancel(true);
                    SocketTimeoutException error = new SocketTimeoutException("ADB operation timed out; connection closed");
                    error.initCause(cause);
                    throw error;
                } catch (InterruptedException cause) {
                    closeQuietly(socket);
                    task.cancel(true);
                    Thread.currentThread().interrupt();
                    InterruptedIOException error = new InterruptedIOException("ADB operation interrupted; connection closed");
                    error.initCause(cause);
                    throw error;
                } catch (ExecutionException failure) {
                    Throwable cause = failure.getCause();
                    if (cause instanceof IOException error) throw error;
                    if (cause instanceof RuntimeException error) throw error;
                    if (cause instanceof Error error) throw error;
                    throw new IOException("ADB operation failed", cause);
                }
            } finally {
                operationRunning.set(false);
            }
        }

        @Override public AdbStream open(String destination) throws IOException {
            return connection.open(destination);
        }

        @Override public boolean supportsFeature(String feature) {
            return connection.supportsFeature(feature);
        }

        // Classic shell has no exit status or distinct stderr: consult the actual output.
        @Override public AdbShellResponse shell(String command) throws IOException {
            return shellV2 ? Dadb.DefaultImpls.shell(this, command) : legacyShell(command);
        }

        @Override public AdbShellStream openShell(String command) throws IOException {

            if (!shellV2) throw new IOException(
                    "this device has no shell v2; use shell() for a single command");
            return Dadb.DefaultImpls.openShell(this, command);
        }

        private AdbShellResponse legacyShell(String command) throws IOException {
            AdbStream stream = connection.open("shell:" + command);
            try {
                Buffer collected = new Buffer();
                BufferedSource source = stream.getSource();
                try {
                    while (source.read(collected, 8192L) != -1L) {  }
                } catch (AdbStreamClosed closed) {

                }
                return new AdbShellResponse(LegacyProtocol.tidyShellOutput(collected.readUtf8()), "", 0);
            } finally {
                closeQuietly(stream);
            }
        }

        @Override public void push(File src, String remotePath, int mode, long lastModifiedMs)
                throws IOException {
            // The pinned dadb File overload opens a Source without closing it.
            // Own the handle explicitly on both the legacy and modern paths.
            try (okio.Source source = Okio.source(src)) {
                push(source, remotePath, mode, lastModifiedMs);
            }
        }

        @Override public void push(okio.Source source, String remotePath, int mode, long lastModifiedMs)
                throws IOException {
            if (!pacedPush) {
                Dadb.DefaultImpls.push(this, source, remotePath, mode, lastModifiedMs);
                return;
            }

            pushLegacy(source, remotePath, mode, lastModifiedMs, LegacySync.DEFAULT_FRAME);
        }

        private PacedStream openLegacySync(int frameLimit) throws IOException {
            if (BRIDGES == null) {
                throw new IOException("legacy pacing is unavailable; check the pinned dadb version");
            }
            AdbStream stream = connection.open("sync:");
            if (!(stream instanceof AdbStreamImpl)) {
                closeQuietly(stream);
                throw new IOException("dadb stream type does not support legacy pacing");
            }
            try {
                return new PacedStream((AdbStreamImpl) stream, frameLimit);
            } catch (IOException | RuntimeException e) {
                closeQuietly(stream);
                throw e;
            }
        }

        private void pushLegacy(okio.Source source, String path, int mode, long modifiedMs,
                                int requestedFrame) throws IOException {
            pushLegacy(source, path, mode, modifiedMs, requestedFrame, n -> {});
        }

        private void pushLegacy(okio.Source source, String path, int mode, long modifiedMs,
                                int requestedFrame, LegacySync.Progress progress) throws IOException {
            int frame = LegacySync.frameLimit(maxPayloadSize, requestedFrame);
            PacedStream stream = null;
            boolean success = false;
            try {
                stream = openLegacySync(frame);
                LegacySync.send(source, stream.getSink(), stream.getSource(), path, mode, modifiedMs, frame, progress);
                stream.getSink().writeUtf8("QUIT").writeIntLe(0).flush();
                success = true;
            } finally {
                // A failed native SYNC session is not safe to reuse. Never retry
                // a partially written file automatically and never send QUIT
                // on a broken transport.
                if (!success) closeQuietly(socket);
                closeQuietly(stream);
            }
        }

        private void pullLegacy(okio.Sink sink, String path, int requestedFrame) throws IOException {
            pullLegacy(sink, path, requestedFrame, n -> {});
        }

        private void pullLegacy(okio.Sink sink, String path, int requestedFrame, LegacySync.Progress progress) throws IOException {
            int frame = LegacySync.frameLimit(maxPayloadSize, requestedFrame);
            PacedStream stream = null;
            boolean success = false;
            try {
                stream = openLegacySync(frame);
                LegacySync.receive(sink, stream.getSink(), stream.getSource(), path, frame, progress);
                stream.getSink().writeUtf8("QUIT").writeIntLe(0).flush();
                success = true;
            } finally {
                if (!success) closeQuietly(socket);
                closeQuietly(stream);
            }
        }

        @Override public void pull(File dst, String remotePath) throws IOException {
            // The pinned dadb File overload does not close its Sink. This
            // leaves the destination locked on Windows even after a successful pull.
            try (okio.Sink sink = Okio.sink(dst)) {
                pull(sink, remotePath);
            }
        }

        @Override public void pull(okio.Sink sink, String remotePath) throws IOException {
            if (pacedPush) pullLegacy(sink, remotePath, LegacySync.DEFAULT_FRAME);
            else Dadb.DefaultImpls.pull(this, sink, remotePath);
        }

        @Override public AdbSyncStream openSync() throws IOException {
            return Dadb.DefaultImpls.openSync(this);
        }

        @Override public void install(File file, String... options) throws IOException {
            Dadb.DefaultImpls.install(this, file, options);
        }

        @Override public void installMultiple(List<? extends File> apks, String... options)
                throws IOException {
            Dadb.DefaultImpls.installMultiple(this, apks, options);
        }

        @Override public void uninstall(String packageName) throws IOException {
            Dadb.DefaultImpls.uninstall(this, packageName);
        }

        @Override public AdbStream execCmd(String... command) throws IOException {
            return Dadb.DefaultImpls.execCmd(this, command);
        }

        @Override public AdbStream abbExec(String... command) throws IOException {
            return Dadb.DefaultImpls.abbExec(this, command);
        }

        @Override public void root() throws IOException {
            Dadb.DefaultImpls.root(this);
        }

        @Override public void unroot() throws IOException {
            Dadb.DefaultImpls.unroot(this);
        }

        @Override public AutoCloseable tcpForward(int hostPort, int targetPort)
                throws InterruptedException {
            return Dadb.DefaultImpls.tcpForward(this, hostPort, targetPort);
        }

        @Override public void close() {
            connection.close();
        }

        @Override public String toString() {
            String line = String.format("link: protocol 0x%08x, max payload %d bytes, features %s",
                    version, maxPayloadSize, features.isEmpty() ? "none announced" : features);

            if (pacedPush) line += BRIDGES == null ? ", paced push UNAVAILABLE" : ", paced push, framed SYNC v1";
            return line;
        }
    }

    // Only read after a peer CLSE has been observed. Never wait for diagnostic
    // data on an otherwise open stream; the operation deadline still applies.
    static String readQueuedSyncFailure(BufferedSource source) throws IOException {
        if (!source.request(8)) return null;
        String id = source.readUtf8(4);
        int length = source.readIntLe();
        if (!"FAIL".equals(id)) return null;
        if (length < 0 || length > 4096) throw new IOException("Invalid SYNC FAIL length");
        return source.readUtf8(length);
    }

    private static final class PacedStream implements AdbStream {

        private final AdbStreamImpl inner;

        private final BufferedSink sink;

        PacedStream(final AdbStreamImpl inner, final int maxPayloadSize) throws IOException {
            this.inner = inner;

            final AdbWriter writer;
            final int localId, remoteId;
            final AdbMessageQueue queue;
            try {
                writer = (AdbWriter) BRIDGES.adbWriter.invoke(null, inner);
                localId = (Integer) BRIDGES.localId.invoke(null, inner);
                remoteId = (Integer) BRIDGES.remoteId.invoke(null, inner);
                queue = (AdbMessageQueue) BRIDGES.messageQueue.get(inner);
            } catch (ReflectiveOperationException e) {
                throw new IOException("cannot reach dadb's stream writer", e);
            }

            final LegacyProtocol.PacedSender sender = new LegacyProtocol.PacedSender(
                    maxPayloadSize, (packet, length) -> {
                // dadb 1.2.7 computes the checksum over the entire byte array,
                // not the offset/length slice. A reused pacing buffer can retain
                // stale bytes from a previous frame. Pass exactly the wire bytes
                // so short final DATA, DONE and QUIT frames have valid checksums.
                byte[] exact = length == packet.length ? packet : java.util.Arrays.copyOf(packet, length);
                writer.writeWrite(localId, remoteId, exact, 0, exact.length);
                try {
                    // Unlike dadb's nextMessage bridge, take() does not discard the
                    // stream queues when CLSE arrives. A previously queued WRTE
                    // may contain the daemon's SYNC FAIL packet.
                    return awaitOkay(queue, localId) != null;
                } catch (AdbStreamClosed closed) {
                    try {
                        String reason = readQueuedSyncFailure(inner.getSource());
                        if (reason != null) {
                            throw new IOException("Remote SYNC FAIL: " + reason, closed);
                        }
                    } catch (IOException diagnostic) {
                        if (diagnostic.getCause() == closed) throw diagnostic;
                        closed.addSuppressed(diagnostic);
                    }
                    throw closed;
                }
            });
            this.sink = Okio.buffer(new Sink() {
                @Override public void write(Buffer source, long byteCount) throws IOException {
                    if (byteCount < 0 || byteCount > source.size()) {
                        throw new IllegalArgumentException("invalid byte count");
                    }
                    while (byteCount > 0) {
                        int n = (int) Math.min(byteCount, maxPayloadSize);
                        byte[] bytes = source.readByteArray(n);
                        sender.accept(bytes, 0, n);
                        byteCount -= n;
                    }
                }

                @Override public void flush() throws IOException {
                    sender.flush();
                }

                @Override public Timeout timeout() {
                    // The operation deadline is enforced at the TCP connection.
                    return Timeout.NONE;
                }

                @Override public void close() throws IOException {
                    sender.flush();
                }
            });
        }

        private static AdbMessage awaitOkay(AdbMessageQueue queue, int localId) throws IOException {
            return queue.take(localId, Constants.CMD_OKAY);
        }

        @Override public BufferedSource getSource() { return inner.getSource(); }

        @Override public BufferedSink getSink() { return sink; }

        @Override public void close() { inner.close(); }
    }
}
