// SPDX-License-Identifier: Apache-2.0
package io.touchbud.legacyadb;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/** Dependency-free regression cases. Run with scripts/test-core.sh or Maven's JUnit wrapper. */
public final class LegacyProtocolChecks {
    private static int cases;
    private interface Checked { void run() throws Exception; }
    private static void test(String name, Checked caseBody) throws Exception {
        caseBody.run();
        ++cases;
        System.out.println("PASS: " + name);
    }
    private static void equal(Object expected, Object actual) {
        if (!expected.equals(actual)) throw new AssertionError("Expected " + expected + ", got " + actual);
    }
    private static void throwsIo(Checked c) throws Exception {
        try { c.run(); } catch (IOException expected) { return; }
        throw new AssertionError("expected IOException");
    }

    public static void main(String[] args) throws Exception {
        cases = 0;
        test("Android 4.x banner absent features", () ->
                equal(Set.of(), LegacyProtocol.parseFeatures("device::ro.product.model=example;")));
        test("modern banner and terminating NUL", () ->
                equal(Set.of("shell_v2", "stat_v2"), LegacyProtocol.parseFeatures("device::features=shell_v2,stat_v2" + (char)0)));
        test("empty features", () ->
                equal(Set.of(), LegacyProtocol.parseFeatures("device::features=;")));
        test("deduplication and exact feature field matching", () ->
                equal(Set.of("shell_v2", "sync"), LegacyProtocol.parseFeatures("device::notfeatures=x;features=shell_v2,,sync,shell_v2")));
        test("classic shell normalization", () ->
                equal("hello\nworld\n", LegacyProtocol.tidyShellOutput("hello\r\nworld\r\n" + (char)0)));
        test("payload sizes accepted", () -> {
            equal(4096, LegacyProtocol.requireMaxPayload(4096));
            equal(1048576, LegacyProtocol.requireMaxPayload(1048576));
        });
        test("invalid max payload rejected", () -> {
            throwsIo(() -> LegacyProtocol.requireMaxPayload(0));
            throwsIo(() -> LegacyProtocol.requireMaxPayload(-1));
            throwsIo(() -> LegacyProtocol.requireMaxPayload(Integer.MAX_VALUE));
        });
        test("4KB packet pacing, no missing or duplicated data", () -> {
            byte[] data = new byte[4096 * 3 + 17];
            for (int i = 0; i < data.length; i++) data[i] = (byte)(i * 13);
            List<Integer> sizes = new ArrayList<>();
            ByteArrayOutputStream received = new ByteArrayOutputStream();
            LegacyProtocol.PacedSender sender = new LegacyProtocol.PacedSender(4096, (packet, length) -> {
                sizes.add(length); received.write(packet, 0, length); return true;
            });
            sender.accept(data, 0, 1000);
            equal(0, sizes.size());
            sender.accept(data, 1000, data.length - 1000);
            equal(List.of(4096, 4096, 4096), sizes);
            sender.flush();
            equal(List.of(4096, 4096, 4096, 17), sizes);
            equal((long)data.length, sender.acknowledgedBytes());
            if (!Arrays.equals(data, received.toByteArray())) throw new AssertionError("byte mismatch");
            sender.flush();
            equal(4, sizes.size());
        });
        test("no further packets after a missing acknowledgement", () -> {
            List<Integer> sizes = new ArrayList<>();
            LegacyProtocol.PacedSender sender = new LegacyProtocol.PacedSender(4096, (packet, length) -> {
                sizes.add(length); return sizes.size() < 2;
            });
            throwsIo(() -> sender.accept(new byte[4096 * 3], 0, 4096 * 3));
            equal(List.of(4096, 4096), sizes);
            equal(4096L, sender.acknowledgedBytes());
            throwsIo(sender::flush);
            throwsIo(() -> sender.accept(new byte[1], 0, 1));
            equal(2, sizes.size());
        });
        test("transport exception makes sender unusable", () -> {
            int[] calls = {0};
            LegacyProtocol.PacedSender sender = new LegacyProtocol.PacedSender(4096, (packet, length) -> {
                ++calls[0]; throw new IOException("disconnected");
            });
            sender.accept(new byte[8], 0, 8);
            throwsIo(sender::flush);
            throwsIo(sender::flush);
            equal(1, calls[0]);
            equal(0L, sender.acknowledgedBytes());
        });
        System.out.println("All " + cases + " protocol regression checks passed.");
    }
}
