// SPDX-License-Identifier: Apache-2.0
package io.touchbud.legacyadb;

import java.io.IOException;
import java.nio.charset.Charset;
import okio.Buffer;
import okio.BufferedSink;
import okio.BufferedSource;
import okio.Sink;
import okio.Source;

/** Classic SYNC v1 records, independent of dadb's header-only flushes.
 * A complete SEND/RECV or DATA record fits within one paced ADB WRTE.
 * The frame limit includes the eight-byte SYNC header.
 */
final class LegacySync {
    static final int DEFAULT_FRAME = 1024;
    private static final int MAX_DATA = 65536;
    private static final Charset ASCII = Charset.forName("US-ASCII");
    private LegacySync() {}

    @FunctionalInterface interface Progress { void bytes(long count); }
    private static final Progress NONE = count -> {};

    static int frameLimit(int negotiated, int requested) throws IOException {
        LegacyProtocol.requireMaxPayload(negotiated);
        if (requested != 512 && requested != 1024 && requested != 2048 && requested != 4096)
            throw new IllegalArgumentException("legacy frame limit must be 512, 1024, 2048 or 4096");
        int limit = Math.min(negotiated, requested);
        if (limit <= 8) throw new IOException("ADB payload too small for SYNC");
        return limit;
    }

    private static byte[] pathBytes(String path) throws IOException {
        if (path == null || path.isEmpty()) throw new IOException("Empty SYNC path");
        for (int i = 0; i < path.length(); i++) {
            char c = path.charAt(i);
            if (c < 32 || c > 126) throw new IOException("Legacy SYNC requires printable ASCII paths");
        }
        byte[] bytes = path.getBytes(ASCII);
        if (bytes.length > 1024) throw new IOException("SYNC path exceeds 1024 bytes");
        return bytes;
    }

    private static void record(BufferedSink wire, String id, int arg, Buffer payload, int limit)
            throws IOException {
        long size = payload == null ? 0 : payload.size();
        if (size + 8 > limit) throw new IOException("SYNC record exceeds selected ADB frame limit");
        Buffer frame = new Buffer().writeUtf8(id).writeIntLe(arg);
        if (payload != null) frame.write(payload, size);
        wire.write(frame, frame.size());
        wire.flush();
    }

    private static void command(BufferedSink wire, String id, String path, int limit) throws IOException {
        byte[] bytes = pathBytes(path);
        record(wire, id, bytes.length, new Buffer().write(bytes), limit);
    }

    static void send(Source source, BufferedSink wire, BufferedSource reply, String path,
                     int mode, long modifiedMs, int limit) throws IOException {
        send(source, wire, reply, path, mode, modifiedMs, limit, NONE);
    }

    static void send(Source source, BufferedSink wire, BufferedSource reply, String path,
                     int mode, long modifiedMs, int limit, Progress progress) throws IOException {
        String stage = "SEND";
        long dataAcknowledged = 0;
        try {
            command(wire, "SEND", path + "," + mode, limit);
            stage = "DATA";
            Buffer data = new Buffer();
            while (true) {
                long n = source.read(data, Math.min(MAX_DATA, limit - 8));
                if (n == -1) break;
                if (n <= 0 || data.size() != n) throw new IOException("Invalid source read");
                record(wire, "DATA", (int)n, data, limit);
                dataAcknowledged += n;
                progress.bytes(dataAcknowledged);
            }
            stage = "DONE";
            record(wire, "DONE", (int)(modifiedMs / 1000), null, limit);
            stage = "STATUS";
            String id = reply.readUtf8(4);
            int arg = reply.readIntLe();
            if ("FAIL".equals(id)) throw remoteFail(reply, arg);
            if (!"OKAY".equals(id) || arg != 0) throw new IOException("Invalid SYNC final status");
        } catch (IOException e) {
            throw new IOException("Legacy SYNC " + stage + " failed after "
                    + dataAcknowledged + " acknowledged file bytes; frame limit " + limit, e);
        }
    }

    static void receive(Sink destination, BufferedSink wire, BufferedSource reply,
                        String path, int limit) throws IOException {
        receive(destination, wire, reply, path, limit, NONE);
    }

    static void receive(Sink destination, BufferedSink wire, BufferedSource reply,
                        String path, int limit, Progress progress) throws IOException {
        String stage = "RECV";
        long received = 0;
        try {
            command(wire, "RECV", path, limit);
            stage = "DATA";
            Buffer data = new Buffer();
            while (true) {
                String id = reply.readUtf8(4);
                int arg = reply.readIntLe();
                if ("DONE".equals(id)) {
                    if (arg != 0) throw new IOException("Invalid SYNC receive DONE");
                    break;
                }
                if ("FAIL".equals(id)) throw remoteFail(reply, arg);
                if (!"DATA".equals(id) || arg <= 0 || arg > MAX_DATA)
                    throw new IOException("Invalid SYNC receive record");
                reply.readFully(data, arg);
                destination.write(data, arg);
                received += arg;
                progress.bytes(received);
            }
            destination.flush();
        } catch (IOException e) {
            throw new IOException("Legacy SYNC " + stage + " failed after "
                    + received + " received file bytes; frame limit " + limit, e);
        }
    }

    private static IOException remoteFail(BufferedSource reply, int length) throws IOException {
        if (length < 0 || length > 4096) throw new IOException("Invalid SYNC FAIL length");
        return new IOException("Remote SYNC FAIL: " + reply.readUtf8(length));
    }
}
