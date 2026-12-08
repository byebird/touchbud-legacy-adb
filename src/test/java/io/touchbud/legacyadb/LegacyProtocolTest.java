// SPDX-License-Identifier: Apache-2.0
package io.touchbud.legacyadb;

import org.junit.jupiter.api.Test;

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
    }
}
