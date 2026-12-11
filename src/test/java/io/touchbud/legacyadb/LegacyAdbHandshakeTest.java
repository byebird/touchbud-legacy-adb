// SPDX-License-Identifier: Apache-2.0
package io.touchbud.legacyadb;

import dadb.Dadb;
import okio.Buffer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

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

    @Test
    @Timeout(12)
    void absentFeaturesAndClassicShell() throws Exception {
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            FutureTask<Void> peer = runPeer(server, socket -> {
                InputStream in = socket.getInputStream();
                OutputStream out = socket.getOutputStream();
                assertEquals(CNXN, read(in).command);
                send(out, CNXN, 0x01000000, 4096, bytes("device::ro.product.model=fixture;\0"));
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
                assertEquals("hello\n", LegacyAdb.runWithTimeout(
                        adb, Duration.ofSeconds(2), connection -> connection.shell("echo hello")).getOutput());
            }
            peer.get(5, TimeUnit.SECONDS);
        }
    }

    @Test
    @Timeout(12)
    void shellDeadlineClosesStalledConnection() throws Exception {
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            FutureTask<Void> peer = runPeer(server, socket -> {
                Message open = acceptService(socket, "shell:echo hello\0");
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
    void interruptClosesPushWaitingForAcknowledgement() throws Exception {
        CountDownLatch packetReceived = new CountDownLatch(1);
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            FutureTask<Void> peer = runPeer(server, socket -> {
                Message open = acceptService(socket, "sync:\0");
                send(socket.getOutputStream(), OKAY, 1, open.arg0, new byte[0]);
                assertEquals(WRTE, read(socket.getInputStream()).command);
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

    private static Message acceptService(Socket socket, String destination) throws IOException {
        InputStream in = socket.getInputStream();
        assertEquals(CNXN, read(in).command);
        send(socket.getOutputStream(), CNXN, 0x01000000, 4096, bytes("device::\0"));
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
        b.getInt(); // checksum may be skipped by modern protocol
        assertEquals(~cmd, b.getInt());
        if (size < 0 || size > 1_048_576) throw new IOException("invalid fixture payload");
        byte[] payload = in.readNBytes(size);
        if (payload.length != size) throw new EOFException("ADB packet truncated");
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
