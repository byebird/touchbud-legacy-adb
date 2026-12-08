// SPDX-License-Identifier: Apache-2.0
package io.touchbud.legacyadb;

import java.io.IOException;
import java.util.LinkedHashSet;
import java.util.Set;

/** Protocol helpers isolated from the third-party transport for deterministic tests. */
final class LegacyProtocol {
    private static final int MAX_ADB_PAYLOAD = 1024 * 1024;

    private LegacyProtocol() { }

    static Set<String> parseFeatures(String banner) {
        Set<String> features = new LinkedHashSet<>();
        int start = banner.indexOf("device::");
        String body = start < 0 ? banner : banner.substring(start + "device::".length());
        for (String field : body.split(";")) {
            int eq = field.indexOf('=');
            if (eq <= 0 || !field.substring(0, eq).equals("features")) continue;
            for (String feature : field.substring(eq + 1).split(",")) {
                String name = feature.replace(String.valueOf((char) 0), "").trim();
                if (!name.isEmpty()) features.add(name);
            }
        }
        return features;
    }

    static String tidyShellOutput(String output) {
        return output.replace("\r\n", "\n").replace(String.valueOf((char) 0), "");
    }

    static int requireMaxPayload(int value) throws IOException {
        if (value <= 0 || value > MAX_ADB_PAYLOAD) {
            throw new IOException("invalid or unsupported ADB maximum payload: " + value);
        }
        return value;
    }

    @FunctionalInterface
    interface PacketTransport {
        /** Write the packet and synchronously wait for a positive acknowledgement. */
        boolean writeAndAwait(byte[] packet, int length) throws IOException;
    }

    /** Coalesces input and never sends another packet until the prior packet has been acknowledged. */
    static final class PacedSender {
        private final byte[] pending;
        private final PacketTransport transport;
        private int size;
        private long acknowledged;
        private boolean failed;

        PacedSender(int maxPayload, PacketTransport transport) throws IOException {
            this.pending = new byte[requireMaxPayload(maxPayload)];
            this.transport = java.util.Objects.requireNonNull(transport);
        }

        void accept(byte[] bytes, int offset, int count) throws IOException {
            ensureHealthy();
            if (offset < 0 || count < 0 || offset > bytes.length - count) {
                throw new IndexOutOfBoundsException("invalid byte range");
            }
            while (count > 0) {
                int n = Math.min(count, pending.length - size);
                System.arraycopy(bytes, offset, pending, size, n);
                size += n;
                count -= n;
                offset += n;
                if (size == pending.length) send();
            }
        }

        void flush() throws IOException {
            ensureHealthy();
            if (size > 0) send();
        }

        long acknowledgedBytes() { return acknowledged; }

        private void ensureHealthy() throws IOException {
            if (failed) throw new IOException("legacy transfer cannot continue after a failed acknowledgement");
        }

        private void send() throws IOException {
            try {
                if (!transport.writeAndAwait(pending, size)) {
                    throw new IOException("ADB sync stream closed after " + acknowledged + " acknowledged bytes");
                }
                acknowledged += size;
                size = 0;
            } catch (IOException | RuntimeException e) {
                failed = true;
                throw e;
            }
        }
    }
}
