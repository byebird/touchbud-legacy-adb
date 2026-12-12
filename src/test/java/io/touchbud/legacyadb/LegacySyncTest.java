// SPDX-License-Identifier: Apache-2.0
package io.touchbud.legacyadb;

import org.junit.jupiter.api.Test;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import okio.Buffer;
import okio.Okio;
import okio.Sink;
import okio.Timeout;
import static org.junit.jupiter.api.Assertions.*;

class LegacySyncTest {
    private static final class Frames implements Sink {
        final List<byte[]> packets = new ArrayList<>();
        private final Buffer pending = new Buffer();
        @Override public void write(Buffer src, long count) { pending.write(src, count); }
        @Override public void flush() {
            if (pending.size() > 0) packets.add(pending.readByteArray());
        }
        @Override public Timeout timeout() { return Timeout.NONE; }
        @Override public void close() {}
    }

    @Test void allFourProfilesKeepCompleteRecordsAndExactPayload() throws Exception {
        byte[] bytes = new byte[10003];
        new java.util.Random(23).nextBytes(bytes);
        for (int limit : new int[]{512, 1024, 2048, 4096}) {
            Frames frames = new Frames();
            LegacySync.send(new Buffer().write(bytes), Okio.buffer(frames),
                    new Buffer().writeUtf8("OKAY").writeIntLe(0), "/data/local/tmp/test.bin",
                    0600, 1700000000000L, LegacySync.frameLimit(4096, limit));
            Buffer reconstructed = new Buffer();
            for (int i = 0; i < frames.packets.size(); i++) {
                byte[] packet = frames.packets.get(i);
                assertTrue(packet.length <= limit);
                Buffer frame = new Buffer().write(packet);
                String id = frame.readUtf8(4);
                int arg = frame.readIntLe();
                if (i == 0) {
                    assertEquals("SEND", id);
                    assertEquals(frame.size(), (long)arg);
                    assertEquals("/data/local/tmp/test.bin,384", frame.readUtf8());
                } else if (i == frames.packets.size()-1) {
                    assertEquals("DONE", id);
                    assertEquals(1700000000, arg);
                    assertEquals(0L, frame.size());
                } else {
                    assertEquals("DATA", id);
                    assertEquals(frame.size(), (long)arg);
                    reconstructed.write(frame, arg);
                }
            }
            assertArrayEquals(bytes, reconstructed.readByteArray());
        }
    }

    @Test void emptyFileHasSendAndDoneOnly() throws Exception {
        Frames frames = new Frames();
        LegacySync.send(new Buffer(), Okio.buffer(frames),
                new Buffer().writeUtf8("OKAY").writeIntLe(0), "/data/local/tmp/empty",
                0600, 0, 512);
        assertEquals(2, frames.packets.size());
    }

    @Test void receiveSupportsMultipleRecordsAndBoundedRequest() throws Exception {
        Frames frames = new Frames();
        Buffer out = new Buffer();
        Buffer reply = new Buffer().writeUtf8("DATA").writeIntLe(3).writeUtf8("abc")
                .writeUtf8("DATA").writeIntLe(2).writeUtf8("de")
                .writeUtf8("DONE").writeIntLe(0);
        LegacySync.receive(out, Okio.buffer(frames), reply, "/data/local/tmp/test.bin", 512);
        assertEquals("abcde", out.readUtf8());
        assertEquals(1, frames.packets.size());
        Buffer request = new Buffer().write(frames.packets.get(0));
        assertEquals("RECV", request.readUtf8(4));
        assertEquals(request.size()-4, (long)request.readIntLe());
        assertEquals("/data/local/tmp/test.bin", request.readUtf8());
    }

    @Test void detectsEarlyEofAndPreservesStageWithoutClaimingSuccess() {
        Frames frames = new Frames();
        IOException error = assertThrows(IOException.class, () -> LegacySync.send(
                new Buffer().writeUtf8("data"), Okio.buffer(frames), new Buffer(),
                "/data/local/tmp/test.bin", 0600, 0, 512));
        assertTrue(error.getMessage().contains("STATUS"));
        assertNotNull(error.getCause());
    }

    @Test void rejectsBadStatusAndOversizedPeerData() {
        Frames frames = new Frames();
        IOException error = assertThrows(IOException.class, () -> LegacySync.send(new Buffer(),
                Okio.buffer(frames), new Buffer().writeUtf8("FAIL").writeIntLe(6).writeUtf8("denied"),
                "/data/local/tmp/test.bin", 0600, 0, 512));
        assertTrue(error.getCause().getMessage().contains("denied"));
        assertThrows(IOException.class, () -> LegacySync.receive(new Buffer(), Okio.buffer(new Frames()),
                new Buffer().writeUtf8("DATA").writeIntLe(65537), "/data/local/tmp/test.bin", 512));
        assertThrows(IOException.class, () -> LegacySync.receive(new Buffer(), Okio.buffer(new Frames()),
                new Buffer().writeUtf8("DATA").writeIntLe(-1), "/data/local/tmp/test.bin", 512));
    }

    @Test void capsFrameAtNegotiatedPayloadAndRejectsBadProfile() throws Exception {
        assertEquals(512, LegacySync.frameLimit(512, 4096));
        assertThrows(IllegalArgumentException.class, () -> LegacySync.frameLimit(4096, 123));
        assertThrows(IOException.class, () -> LegacySync.frameLimit(8, 512));
    }

    @Test void progressCountsExactDataNotProtocolBytes() throws Exception {
        List<Long> sent = new ArrayList<>();
        byte[] bytes = new byte[1001];
        LegacySync.send(new Buffer().write(bytes), Okio.buffer(new Frames()),
                new Buffer().writeUtf8("OKAY").writeIntLe(0), "/data/local/tmp/test.bin",
                0600, 0, 512, sent::add);
        assertEquals(List.of(504L, 1001L), sent);
        List<Long> received = new ArrayList<>();
        Buffer destination = new Buffer();
        Buffer reply = new Buffer().writeUtf8("DATA").writeIntLe(3).writeUtf8("abc")
                .writeUtf8("DATA").writeIntLe(2).writeUtf8("de")
                .writeUtf8("DONE").writeIntLe(0);
        LegacySync.receive(destination, Okio.buffer(new Frames()), reply, "/data/local/tmp/test.bin",
                4096, received::add);
        assertEquals(List.of(3L, 5L), received);
        assertEquals("abcde", destination.readUtf8());
    }

    @Test void failedFrameDoesNotReportAcknowledgedBytes() {
        List<Long> sent = new ArrayList<>();
        int[] writes = {0};
        Sink sink = new Sink() {
            @Override public void write(Buffer b, long n) throws IOException {
                b.skip(n);
                if (++writes[0] == 3) throw new IOException("peer disconnected");
            }
            @Override public void flush() {}
            @Override public Timeout timeout() { return Timeout.NONE; }
            @Override public void close() {}
        };
        assertThrows(IOException.class, () -> LegacySync.send(
                new Buffer().write(new byte[2000]), Okio.buffer(sink), new Buffer(),
                "/data/local/tmp/test.bin", 0600, 0, 512, sent::add));
        assertEquals(List.of(504L), sent);
    }

    @Test void noDataOrDoneAfterFailedFrame() {
        int[] writes = {0};
        Sink sink = new Sink() {
            @Override public void write(Buffer b, long n) throws IOException {
                b.skip(n);
                if (++writes[0] == 2) throw new IOException("peer disconnected");
            }
            @Override public void flush() {}
            @Override public Timeout timeout() { return Timeout.NONE; }
            @Override public void close() {}
        };
        IOException error = assertThrows(IOException.class, () -> LegacySync.send(
                new Buffer().write(new byte[2000]), Okio.buffer(sink), new Buffer(),
                "/data/local/tmp/test.bin", 0600, 0, 512));
        assertTrue(error.getMessage().contains("DATA"));
        assertTrue(error.getMessage().contains("0 acknowledged file bytes"));
        assertEquals(2, writes[0]);
    }
}
