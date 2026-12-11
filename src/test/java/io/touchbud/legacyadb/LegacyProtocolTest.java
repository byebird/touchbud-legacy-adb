// SPDX-License-Identifier: Apache-2.0
package io.touchbud.legacyadb;

import org.junit.jupiter.api.Test;
import java.io.IOException;
import okio.Buffer;
import static org.junit.jupiter.api.Assertions.*;

class LegacyProtocolTest {
    @Test
    void coreRegressions() throws Exception {
        LegacyProtocolChecks.main(new String[0]);
    }

    @Test
    void pinnedDadbBridgeAbi() throws Exception {
        Class<?> stream = dadb.AdbStreamImpl.class;
        stream.getDeclaredMethod("access$getAdbWriter$p", stream);
        stream.getDeclaredMethod("access$getLocalId$p", stream);
        stream.getDeclaredMethod("access$getRemoteId$p", stream);
        stream.getDeclaredMethod("access$nextMessage", stream, int.class);
        assertEquals(dadb.AdbMessageQueue.class, stream.getDeclaredField("messageQueue").getType());
    }

    @Test
    void queuedSyncFailureRetainsDaemonReason() throws Exception {
        String reason = "permission denied";
        Buffer wire = new Buffer().writeUtf8("FAIL").writeIntLe(reason.length()).writeUtf8(reason);
        assertEquals(reason, LegacyAdb.readQueuedSyncFailure(wire));
        assertEquals(0L, wire.size());
    }

    @Test
    void queuedSyncFailureWithoutPayloadIsNotFabricated() throws Exception {
        assertNull(LegacyAdb.readQueuedSyncFailure(new Buffer()));
        assertNull(LegacyAdb.readQueuedSyncFailure(new Buffer().writeUtf8("OKAY").writeIntLe(0)));
        assertThrows(IOException.class, () -> LegacyAdb.readQueuedSyncFailure(
                new Buffer().writeUtf8("FAIL").writeIntLe(4097)));
        assertThrows(IOException.class, () -> LegacyAdb.readQueuedSyncFailure(
                new Buffer().writeUtf8("FAIL").writeIntLe(-1)));
        assertThrows(IOException.class, () -> LegacyAdb.readQueuedSyncFailure(
                new Buffer().writeUtf8("FAIL").writeIntLe(4).writeUtf8("x")));
    }

    @Test
    void legacyHeaderAckThenCloseDoesNotSendMoreData() throws Exception {
        int[] packets = {0};
        LegacyProtocol.PacedSender sender = new LegacyProtocol.PacedSender(4096, (packet, length) -> {
            if (++packets[0] == 1) {
                assertEquals(93, length);
                return true;
            }
            throw new IOException("Remote SYNC FAIL: permission denied");
        });
        sender.accept(new byte[93], 0, 93);
        sender.flush();
        sender.accept(new byte[8], 0, 8);
        IOException e = assertThrows(IOException.class, sender::flush);
        assertTrue(e.getMessage().contains("permission denied"));
        assertEquals(93L, sender.acknowledgedBytes());
        assertThrows(IOException.class, sender::flush);
        assertEquals(2, packets[0]);
    }
}
