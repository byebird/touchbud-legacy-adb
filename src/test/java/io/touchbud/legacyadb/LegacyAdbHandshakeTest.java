// SPDX-License-Identifier: Apache-2.0
package io.touchbud.legacyadb;

import dadb.Dadb;
import okio.Buffer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/** Loopback ADB daemon fixture: no physical device, credentials, or external network needed. */
class LegacyAdbHandshakeTest {
    private static final int CNXN = command("CNXN");
    private static final int OPEN = command("OPEN");
    private static final int OKAY = command("OKAY");
    private static final int WRTE = command("WRTE");
    private static final int CLSE = command("CLSE");
    private static final int AUTH = command("AUTH");

    @ParameterizedTest
    @ValueSource(strings = {"device::ro.product.model=fixture;", "device::features=stat_v2", "recovery::"})
    @Timeout(12)
    void classicShellDoesNotClaimSuccess(String banner) throws Exception {
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            FutureTask<Void> peer = runPeer(server, socket -> {
                InputStream in = socket.getInputStream();
                OutputStream out = socket.getOutputStream();
                assertEquals(CNXN, read(in).command);
                send(out, CNXN, 0x01000000, 4096, bytes(banner + "\0"));
                Message open = read(in);
                assertEquals(OPEN, open.command);
                assertEquals("shell:echo hello\0", new String(open.payload, StandardCharsets.UTF_8));
                int localId = open.arg0;
                int remoteId = 1;
                send(out, OKAY, remoteId, localId, new byte[0]);
                send(out, WRTE, remoteId, localId, bytes("hello\r\n"));
                Message ack = read(in);
                assertEquals(OKAY, ack.command);
                assertEquals(localId, ack.arg0);
                assertEquals(remoteId, ack.arg1);
                send(out, CLSE, remoteId, localId, new byte[0]);
                // A compatible peer may send a reciprocal CLSE before disconnecting.
                try { read(in); } catch (EOFException expected) { }
            });
            try (Dadb adb = LegacyAdb.create(server.getInetAddress().getHostAddress(), server.getLocalPort(), null)) {
                assertFalse(adb.supportsFeature("shell_v2"));
                assertThrows(IOException.class, () -> LegacyAdb.runWithTimeout(
                        adb, Duration.ofSeconds(2), connection -> connection.openShell("echo hello")));
                LegacyAdb.ShellResult result = LegacyAdb.runWithTimeout(
                        adb, Duration.ofSeconds(2), connection -> LegacyAdb.shellResult(connection, "echo hello"));
                assertEquals("hello\n", result.output());
                assertTrue(result.exitCode().isEmpty());
                assertEquals("", result.errorOutput());
            }
            peer.get(5, TimeUnit.SECONDS);
        }
    }

    @Test
    @Timeout(12)
    void shellV2PreservesSeparateOutputAndUnsignedExitCode() throws Exception {
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            FutureTask<Void> peer = runPeer(server, socket -> {
                Message open = acceptService(socket, "shell,v2,raw:fixture\0", "device::features=shell_v2\0");
                InputStream in = socket.getInputStream();
                OutputStream out = socket.getOutputStream();
                send(out, OKAY, 1, open.arg0, new byte[0]);
                send(out, WRTE, 1, open.arg0, new byte[] {1, 1, 0, 0, 0, 'o',
                        2, 1, 0, 0, 0, 'e', 3, 1, 0, 0, 0, (byte) 200});
                assertEquals(OKAY, read(in).command);
                assertEquals(CLSE, read(in).command);
                send(out, CLSE, 1, open.arg0, new byte[0]);
            });
            try (Dadb adb = LegacyAdb.create(server.getInetAddress().getHostAddress(), server.getLocalPort(), null)) {
                LegacyAdb.ShellResult result = LegacyAdb.runWithTimeout(
                        adb, Duration.ofSeconds(2), connection -> LegacyAdb.shellResult(connection, "fixture"));
                assertEquals("o", result.output());
                assertEquals("e", result.errorOutput());
                assertEquals(200, result.exitCode().orElseThrow());
                peer.get(3, TimeUnit.SECONDS);
            }
        }
    }

    @Test
    @Timeout(12)
    void reportsOnlySupportedDevicePropertiesOnClassicShell() throws Exception {
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            FutureTask<Void> peer = runPeer(server, socket -> {
                Message open = acceptService(socket, "shell:getprop\0", "device::\0");
                InputStream in = socket.getInputStream();
                OutputStream out = socket.getOutputStream();
                send(out, OKAY, 1, open.arg0, new byte[0]);
                send(out, WRTE, 1, open.arg0, bytes("[ro.product.manufacturer]: [Fixture Vendor]\r\n"
                        + "[ro.product.model]: [Legacy Box]\r\n[ro.build.version.release]: [4.4.2]\r\n"
                        + "[ro.build.version.sdk]: [19]\r\n[ro.serialno]: [unrelated]\r\n"));
                assertEquals(OKAY, read(in).command);
                send(out, CLSE, 1, open.arg0, new byte[0]);
                try { read(in); } catch (EOFException expected) { }
            });
            try (Dadb adb = LegacyAdb.create(server.getInetAddress().getHostAddress(), server.getLocalPort(), null)) {
                LegacyAdb.DeviceInfo info = LegacyAdb.deviceInfo(adb, Duration.ofSeconds(2));
                assertEquals("Fixture Vendor", info.manufacturer());
                assertEquals("Legacy Box", info.model());
                assertEquals("4.4.2", info.release());
                assertEquals(19, info.sdk().orElseThrow());
                assertEquals("", info.abi());
            }
            peer.get(3, TimeUnit.SECONDS);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"match", "mismatch", "file", "progress"})
    @Timeout(12)
    void verifiesUploadedBytesThroughLegacySync(String variant, @TempDir Path temp) throws Exception {
        boolean matches = !variant.equals("mismatch");
        // Full paced frames followed by a short nonzero tail expose checksum
        // contamination from bytes left in the reused backing array.
        byte[] sent = new byte[1016 * 3 + 64];
        new java.util.Random(23).nextBytes(sent);
        byte[] received = sent.clone();
        if (!matches) received[received.length - 1] ^= 0x55;
        assertEquals(sent.length, received.length);
        Path file = Files.write(temp.resolve("fixture.txt"), sent);
        String path = "/data/local/tmp/fixture.txt";
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            FutureTask<Void> peer = runPeer(server, socket -> {
                InputStream in = socket.getInputStream();
                OutputStream out = socket.getOutputStream();
                Message push = acceptService(socket, "sync:\0", "device::\0");
                send(out, OKAY, 1, push.arg0, new byte[0]);
                Buffer fileBytes = new Buffer();
                String destination = path + ",420";
                int dataFrames = 0;
                boolean sawSend = false;
                while (true) {
                    Message packet = read(in);
                    assertEquals(WRTE, packet.command);
                    assertTrue(packet.payload.length <= 1024);
                    Buffer frame = new Buffer().write(packet.payload);
                    String type = frame.readUtf8(4);
                    int arg = frame.readIntLe();
                    if ("SEND".equals(type)) {
                        assertFalse(sawSend);
                        assertEquals((long)arg, frame.size());
                        assertEquals(destination, frame.readUtf8());
                        sawSend = true;
                    } else if ("DATA".equals(type)) {
                        assertTrue(sawSend);
                        assertEquals((long)arg, frame.size(), "record must not be split across WRTE packets");
                        assertEquals(dataFrames < 3 ? 1016 : 64, arg);
                        fileBytes.write(frame, arg);
                        dataFrames++;
                        if (variant.equals("progress")) Thread.sleep(250);
                    } else {
                        assertEquals("DONE", type);
                        assertEquals(0L, frame.size());
                    }
                    send(out, OKAY, 1, push.arg0, new byte[0]);
                    if ("DONE".equals(type)) break;
                }
                assertEquals(4, dataFrames);
                assertArrayEquals(sent, fileBytes.readByteArray());
                send(out, WRTE, 1, push.arg0, bytes("OKAY\0\0\0\0"));
                assertEquals(OKAY, read(in).command);
                finishSync(in, out, push.arg0, 1);

                Message pull = read(in);
                assertEquals(OPEN, pull.command);
                assertEquals("sync:\0", new String(pull.payload, StandardCharsets.UTF_8));
                send(out, OKAY, 2, pull.arg0, new byte[0]);
                Buffer getRequest = new Buffer();
                while (getRequest.size() < 8 + path.length()) {
                    Message get = read(in);
                    assertEquals(WRTE, get.command);
                    assertEquals(8 + path.length(), get.payload.length);
                    getRequest.write(get.payload);
                    send(out, OKAY, 2, pull.arg0, new byte[0]);
                }
                assertEquals("RECV", getRequest.readUtf8(4));
                assertEquals(path, getRequest.readUtf8(getRequest.readIntLe()));
                byte[] response = new Buffer().writeUtf8("DATA").writeIntLe(received.length)
                        .write(received).writeUtf8("DONE").writeIntLe(0).readByteArray();
                send(out, WRTE, 2, pull.arg0, response);
                assertEquals(OKAY, read(in).command);
                finishSync(in, out, pull.arg0, 2);
            });
            try (Dadb adb = LegacyAdb.create(server.getInetAddress().getHostAddress(), server.getLocalPort(), null)) {
                Duration timeout = Duration.ofSeconds(4);
                if (variant.equals("file")) {
                    Path returned = temp.resolve("returned.txt");
                    LegacyAdb.runWithTimeout(adb, timeout, connection -> {
                        connection.push(file.toFile(), path, 0644, 0);
                        connection.pull(returned.toFile(), path);
                        return null;
                    });
                    assertArrayEquals(sent, Files.readAllBytes(returned));
                    // Windows rejects deletion while a File Source/Sink remains open.
                    // Check before disconnecting so transport shutdown cannot hide a leak.
                    Files.delete(file);
                    Files.delete(returned);
                } else if (variant.equals("progress")) {
                    String expected = okio.ByteString.of(sent).sha256().hex();
                    assertEquals(expected, LegacyAdb.pushVerified(adb, timeout, Duration.ofMillis(800),
                            file.toFile(), path, 0644, 0, 1024, (phase, count) -> {}));
                } else if (matches) {
                    String expected = okio.ByteString.of(sent).sha256().hex();
                    assertEquals(expected, LegacyAdb.pushVerified(adb, timeout, file.toFile(), path, 0644, 0));
                } else {
                    IOException error = assertThrows(IOException.class,
                            () -> LegacyAdb.pushVerified(adb, timeout, file.toFile(), path, 0644, 0));
                    assertEquals("Uploaded file did not match its SHA-256 on read-back", error.getMessage());
                }
                peer.get(3, TimeUnit.SECONDS);
            }
        }
    }

    private static void finishSync(InputStream in, OutputStream out, int localId, int remoteId) throws IOException {
        Message quit = read(in);
        assertEquals(WRTE, quit.command);
        assertArrayEquals(bytes("QUIT\0\0\0\0"), quit.payload);
        send(out, OKAY, remoteId, localId, new byte[0]);
        assertEquals(CLSE, read(in).command);
        send(out, CLSE, remoteId, localId, new byte[0]);
    }

    @Test
    @Timeout(12)
    void shellDeadlineClosesStalledConnection() throws Exception {
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            FutureTask<Void> peer = runPeer(server, socket -> {
                Message open = acceptService(socket, "shell:echo hello\0", "device::\0");
                send(socket.getOutputStream(), OKAY, 1, open.arg0, new byte[0]);
                assertEquals(-1, socket.getInputStream().read());
            });
            try (Dadb adb = LegacyAdb.create(server.getInetAddress().getHostAddress(), server.getLocalPort(), null)) {
                assertThrows(SocketTimeoutException.class, () -> LegacyAdb.runWithTimeout(
                        adb, Duration.ofSeconds(1), connection -> connection.shell("echo hello")));
                assertThrows(IOException.class, () -> LegacyAdb.runWithTimeout(
                        adb, Duration.ofSeconds(1), connection -> fail("closed connection started another operation")));
                peer.get(3, TimeUnit.SECONDS);
            }
        }
    }

    @Test
    @Timeout(12)
    void idleDeadlineClosesStalledSync(@TempDir Path temp) throws Exception {
        Path file = Files.write(temp.resolve("fixture.bin"), new byte[2048]);
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            FutureTask<Void> peer = runPeer(server, socket -> {
                Message open = acceptService(socket, "sync:\\0", "device::\\0");
                send(socket.getOutputStream(), OKAY, 1, open.arg0, new byte[0]);
                assertEquals(WRTE, read(socket.getInputStream()).command);
                assertEquals(-1, socket.getInputStream().read());
            });
            try (Dadb adb = LegacyAdb.create(server.getInetAddress().getHostAddress(), server.getLocalPort(), null)) {
                SocketTimeoutException error = assertThrows(SocketTimeoutException.class,
                        () -> LegacyAdb.pushVerified(adb, Duration.ofSeconds(4), Duration.ofMillis(500),
                                file.toFile(), "/data/local/tmp/fixture.bin", 0600, 0, 1024, (phase, count) -> {}));
                assertEquals("no transfer progress", error.getCause().getMessage());
                assertThrows(IOException.class, () -> LegacyAdb.runWithTimeout(
                        adb, Duration.ofSeconds(1), connection -> fail("closed connection reused")));
                peer.get(3, TimeUnit.SECONDS);
            }
        }
    }

    @Test
    void profileSelectionNeverExceedsQualifiedMaximum() {
        var slow = new LinkResilience.LinkSample(80, 120, 300, 3);
        var fast = new LinkResilience.LinkSample(1, 5, 12, 3);
        assertEquals(4096, LinkResilience.recommendFrame(slow, 4096));
        assertEquals(1024, LinkResilience.recommendFrame(slow, 1024));
        assertEquals(512, LinkResilience.recommendFrame(slow, 512));
        assertEquals(1024, LinkResilience.recommendFrame(fast, 4096));
        assertThrows(IllegalArgumentException.class, () -> LinkResilience.recommendFrame(slow, 8192));
    }

    @Test
    @Timeout(12)
    void interruptClosesPushWaitingForAcknowledgement() throws Exception {
        CountDownLatch packetReceived = new CountDownLatch(1);
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            FutureTask<Void> peer = runPeer(server, socket -> {
                Message open = acceptService(socket, "sync:\0", "device::features=stat_v2\0");
                send(socket.getOutputStream(), OKAY, 1, open.arg0, new byte[0]);
                Message packet = read(socket.getInputStream());
                assertEquals(WRTE, packet.command);
                assertTrue(packet.payload.length <= 4096);
                packetReceived.countDown();
                assertEquals(-1, socket.getInputStream().read());
            });
            try (Dadb adb = LegacyAdb.create(server.getInetAddress().getHostAddress(), server.getLocalPort(), null)) {
                FutureTask<Void> result = new FutureTask<>(() -> {
                    InterruptedIOException error = assertThrows(InterruptedIOException.class,
                            () -> LegacyAdb.runWithTimeout(adb, Duration.ofSeconds(30), connection -> {
                                connection.push(new Buffer().write(new byte[8192]), "/data/local/tmp/fixture.txt", 0644, 0);
                                return null;
                            }));
                    assertInstanceOf(InterruptedException.class, error.getCause());
                    assertTrue(Thread.currentThread().isInterrupted());
                    return null;
                });
                Thread caller = new Thread(result, "legacy-adb-test-caller");
                caller.setDaemon(true);
                caller.start();
                try {
                    assertTrue(packetReceived.await(4, TimeUnit.SECONDS), "push did not send its first packet");
                    assertThrows(IllegalStateException.class, () -> LegacyAdb.runWithTimeout(
                            adb, Duration.ofSeconds(1), connection -> fail("concurrent timed operation began")));
                } finally {
                    caller.interrupt();
                }
                result.get(3, TimeUnit.SECONDS);
                peer.get(3, TimeUnit.SECONDS);
            }
        }
    }

    private static Message acceptService(Socket socket, String destination, String banner) throws IOException {
        InputStream in = socket.getInputStream();
        assertEquals(CNXN, read(in).command);
        send(socket.getOutputStream(), CNXN, 0x01000000, 4096, bytes(banner));
        Message open = read(in);
        assertEquals(OPEN, open.command);
        assertEquals(destination, new String(open.payload, StandardCharsets.UTF_8));
        return open;
    }

    @Test
    @Timeout(12)
    void refusesAuthorizationWithoutAKey() throws Exception {
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            FutureTask<Void> peer = runPeer(server, socket -> {
                assertEquals(CNXN, read(socket.getInputStream()).command);
                send(socket.getOutputStream(), AUTH, 1, 0, new byte[20]);
            });
            assertThrows(IOException.class, () ->
                LegacyAdb.create(server.getInetAddress().getHostAddress(), server.getLocalPort(), null));
            peer.get(5, TimeUnit.SECONDS);
        }
    }

    @FunctionalInterface private interface Peer { void run(Socket socket) throws Exception; }
    private static FutureTask<Void> runPeer(ServerSocket server, Peer behavior) {
        FutureTask<Void> task = new FutureTask<>(() -> {
            try (Socket socket = server.accept()) {
                socket.setSoTimeout(5000);
                behavior.run(socket);
            }
            return null;
        });
        Thread thread = new Thread(task, "legacy-adb-test-peer");
        thread.setDaemon(true);
        thread.start();
        return task;
    }

    private record Message(int command, int arg0, int arg1, byte[] payload) { }

    private static Message read(InputStream in) throws IOException {
        byte[] header = in.readNBytes(24);
        if (header.length != 24) throw new EOFException("ADB header truncated");
        ByteBuffer b = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN);
        int cmd = b.getInt(), arg0 = b.getInt(), arg1 = b.getInt(), size = b.getInt();
        int checksum = b.getInt();
        assertEquals(~cmd, b.getInt());
        if (size < 0 || size > 1_048_576) throw new IOException("invalid fixture payload");
        byte[] payload = in.readNBytes(size);
        if (payload.length != size) throw new EOFException("ADB packet truncated");
        // The fixture advertises classic 0x01000000. Its peer must send
        // correct checksums on every legacy WRTE, including short tails.
        if (cmd == WRTE) {
            int expected = 0;
            for (byte value : payload) expected += value & 0xff;
            assertEquals(expected, checksum, "wire checksum must cover exactly the transmitted bytes");
        }
        return new Message(cmd, arg0, arg1, payload);
    }

    private static void send(OutputStream out, int cmd, int arg0, int arg1, byte[] payload) throws IOException {
        int checksum = 0;
        for (byte value : payload) checksum += value & 0xff;
        byte[] header = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
                .putInt(cmd).putInt(arg0).putInt(arg1).putInt(payload.length)
                .putInt(checksum).putInt(~cmd).array();
        out.write(header);
        out.write(payload);
        out.flush();
    }

    private static int command(String s) {
        return ByteBuffer.wrap(s.getBytes(StandardCharsets.US_ASCII))
                .order(ByteOrder.LITTLE_ENDIAN).getInt();
    }

    private static byte[] bytes(String s) { return s.getBytes(StandardCharsets.UTF_8); }
}
