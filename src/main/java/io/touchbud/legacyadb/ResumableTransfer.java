// SPDX-License-Identifier: Apache-2.0
package io.touchbud.legacyadb;

import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * Opt-in chunked upload coordinator for a cooperating, authorized endpoint.
 * Not a SYNC v1 resume extension. The endpoint must implement the staging,
 * identity, quota, atomic publication and deadline contracts below.
 */
public final class ResumableTransfer {
    private ResumableTransfer() {}
    public static final int DEFAULT_CHUNK = 1024 * 1024;
    public static final long MAX_FILE = 50L * 1024 * 1024;
    private static final int MIN_CHUNK = 64 * 1024;
    private static final int MAX_CHUNK = 4 * 1024 * 1024;
    private static final int MAGIC = 0x54425231; // TBR1

    public record Manifest(UUID session, String endpointId, String destinationId,
                           long size, int chunkSize, String sha256, List<String> chunks) {
        public Manifest {
            Objects.requireNonNull(session, "session");
            validateId(endpointId);
            validateId(destinationId);
            if (size < 0 || size > MAX_FILE || chunkSize < MIN_CHUNK || chunkSize > MAX_CHUNK)
                throw new IllegalArgumentException("file or chunk size outside supported bounds");
            chunks = Collections.unmodifiableList(new ArrayList<>(chunks));
            if (chunks.size() != (size + chunkSize - 1) / chunkSize || !validHash(sha256)
                    || chunks.stream().anyMatch(h -> !validHash(h)))
                throw new IllegalArgumentException("invalid manifest digests or chunk count");
        }
        public int length(int index) {
            if (index < 0 || index >= chunks.size()) throw new IndexOutOfBoundsException("chunk index");
            return (int)Math.min(chunkSize, size - (long)index * chunkSize);
        }
    }

    private static void validateId(String id) {
        if (id == null || !id.matches("[A-Za-z0-9._-]{1,128}") || id.equals(".") || id.equals(".."))
            throw new IllegalArgumentException("invalid logical endpoint/destination identifier");
    }

    private static boolean validHash(String h) {
        return h != null && h.matches("[0-9a-f]{64}");
    }

    static MessageDigest digest() {
        try { return MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException e) { throw new AssertionError(e); }
    }

    static String hex(byte[] bytes) {
        StringBuilder out = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            out.append(Character.forDigit((b & 255) >>> 4, 16));
            out.append(Character.forDigit(b & 15, 16));
        }
        return out.toString();
    }

    static String hash(byte[] bytes) { return hex(digest().digest(bytes)); }

    /** Source must remain stable throughout preparation and upload. */
    public static Manifest prepare(Path source, String endpointId, String destinationId,
                                   int chunkSize) throws IOException {
        validateId(endpointId);
        validateId(destinationId);
        if (chunkSize < MIN_CHUNK || chunkSize > MAX_CHUNK)
            throw new IllegalArgumentException("invalid chunk size");
        long size = Files.size(source);
        if (size > MAX_FILE) throw new IOException("source exceeds 50 MiB limit");
        MessageDigest full = digest();
        List<String> chunks = new ArrayList<>();
        try (InputStream in = Files.newInputStream(source)) {
            long left = size;
            while (left > 0) {
                interrupted();
                int count = (int)Math.min(left, chunkSize);
                byte[] bytes = readBytes(in, count);
                if (bytes.length != count) throw new IOException("source changed during preparation");
                full.update(bytes);
                chunks.add(hash(bytes));
                left -= count;
            }
            if (in.read() != -1) throw new IOException("source changed during preparation");
        }
        return new Manifest(UUID.randomUUID(), endpointId, destinationId, size, chunkSize,
                hex(full.digest()), chunks);
    }

    /** Save the immutable resume token atomically in a caller-owned private directory. */
    public static void save(Manifest manifest, Path checkpoint) throws IOException {
        Path target = checkpoint.toAbsolutePath();
        Path temp = Files.createTempFile(target.getParent(), ".resume-", ".tmp");
        try {
            try (DataOutputStream out = new DataOutputStream(Files.newOutputStream(temp))) {
                out.writeInt(MAGIC);
                out.writeUTF(manifest.session().toString());
                out.writeUTF(manifest.endpointId());
                out.writeUTF(manifest.destinationId());
                out.writeLong(manifest.size());
                out.writeInt(manifest.chunkSize());
                out.writeUTF(manifest.sha256());
                out.writeInt(manifest.chunks().size());
                for (String hash : manifest.chunks()) out.writeUTF(hash);
            }
            Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(temp); }
    }

    public static Manifest load(Path checkpoint) throws IOException {
        if (Files.size(checkpoint) > 128 * 1024) throw new IOException("checkpoint too large");
        try (DataInputStream in = new DataInputStream(Files.newInputStream(checkpoint))) {
            if (in.readInt() != MAGIC) throw new IOException("unknown checkpoint format");
            UUID id = UUID.fromString(in.readUTF());
            String endpoint = in.readUTF(), destination = in.readUTF();
            long size = in.readLong();
            int chunk = in.readInt();
            String full = in.readUTF();
            int count = in.readInt();
            if (count < 0 || count > MAX_FILE / MIN_CHUNK) throw new IOException("invalid chunk count");
            List<String> hashes = new ArrayList<>(count);
            for (int i = 0; i < count; i++) hashes.add(in.readUTF());
            if (in.read() != -1) throw new IOException("unexpected checkpoint data");
            return new Manifest(id, endpoint, destination, size, chunk, full, hashes);
        } catch (IllegalArgumentException e) { throw new IOException("invalid checkpoint", e); }
    }

    public enum Publication { STAGING, COMMITTED }

    /**
     * Endpoint is bound to an authenticated target and logical destination by the caller.
     * Each call must honor the remaining deadline and cancellation. No general shell
     * command execution is implied. open must validate manifest, identity, quota,
     * session ownership and atomic publication capability; COMMITTED must mean the
     * published object still matches the manifest. Only one writer per session/destination.
     * chunkHash must freshly hash stored bytes, not just return a cached manifest value.
     * putChunk may replace only a session-owned chunk, never the published destination.
     * commit must revalidate all chunks, verify assembled size/SHA-256 and atomically
     * publish under the agreed overwrite policy. On uncertain outcome a later open
     * must safely reconcile it. No partial publication. Cleanup is explicit and scoped.
     */
    public interface Endpoint {
        Publication open(Manifest manifest, Duration remaining) throws IOException;
        Optional<String> chunkHash(Manifest manifest, int index, Duration remaining) throws IOException;
        void putChunk(Manifest manifest, int index, byte[] bytes, Duration remaining) throws IOException;
        void commit(Manifest manifest, Duration remaining) throws IOException;
    }

    @FunctionalInterface public interface Observer {
        void progress(long verifiedBytes, long totalBytes, int reusedChunks, int sentChunks);
    }

    public record Result(long verifiedBytes, int reusedChunks, int sentChunks, boolean alreadyCommitted) {}

    /** Resume explicitly using the same persisted manifest; no blind retry or append. */
    public static Result upload(Path source, Manifest manifest, Endpoint endpoint,
                                Duration timeout, Observer observer) throws IOException {
        Objects.requireNonNull(manifest, "manifest");
        Objects.requireNonNull(endpoint, "endpoint");
        Objects.requireNonNull(observer, "observer");
        Deadline deadline = new Deadline(timeout);
        // Verify the whole source before any remote mutation, even when resuming.
        Manifest actual = prepare(source, manifest.endpointId(), manifest.destinationId(), manifest.chunkSize());
        if (actual.size() != manifest.size() || !actual.sha256().equals(manifest.sha256())
                || !actual.chunks().equals(manifest.chunks()))
            throw new IOException("source differs from checkpoint");
        Publication state = endpoint.open(manifest, deadline.remaining());
        if (state == Publication.COMMITTED) {
            observer.progress(manifest.size(), manifest.size(), 0, 0);
            return new Result(manifest.size(), 0, 0, true);
        }
        if (state != Publication.STAGING) throw new IOException("unexpected endpoint state");
        long verified = 0;
        int reused = 0, sent = 0;
        MessageDigest full = digest();
        try (InputStream in = Files.newInputStream(source)) {
            for (int i = 0; i < manifest.chunks().size(); i++) {
                deadline.remaining();
                byte[] bytes = readBytes(in, manifest.length(i));
                String expected = manifest.chunks().get(i);
                if (bytes.length != manifest.length(i) || !hash(bytes).equals(expected))
                    throw new IOException("source changed during upload");
                full.update(bytes);
                if (endpoint.chunkHash(manifest, i, deadline.remaining()).filter(expected::equals).isPresent()) {
                    reused++;
                } else {
                    endpoint.putChunk(manifest, i, bytes, deadline.remaining());
                    if (endpoint.chunkHash(manifest, i, deadline.remaining()).filter(expected::equals).isEmpty())
                        throw new IOException("staged chunk digest mismatch at index " + i);
                    sent++;
                }
                verified += bytes.length;
                observer.progress(verified, manifest.size(), reused, sent);
            }
            if (in.read() != -1 || !hex(full.digest()).equals(manifest.sha256()))
                throw new IOException("source changed during upload");
        }
        endpoint.commit(manifest, deadline.remaining());
        return new Result(verified, reused, sent, false);
    }

    // Avoid newer InputStream methods on Android 6.
    private static byte[] readBytes(InputStream in, int count) throws IOException {
        byte[] bytes = new byte[count];
        int offset = 0;
        while (offset < count) {
            interrupted();
            int n = in.read(bytes, offset, count - offset);
            if (n < 0) break;
            if (n == 0) throw new IOException("source read made no progress");
            offset += n;
        }
        return offset == count ? bytes : Arrays.copyOf(bytes, offset);
    }

    static void interrupted() throws InterruptedIOException {
        if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException("transfer interrupted");
    }

    static final class Deadline {
        private final long start = System.nanoTime(), nanos;
        Deadline(Duration timeout) {
            Objects.requireNonNull(timeout, "timeout");
            if (timeout.isNegative() || timeout.isZero() || timeout.compareTo(Duration.ofMinutes(90)) > 0)
                throw new IllegalArgumentException("timeout must be positive and at most 90 minutes");
            nanos = timeout.toNanos();
        }
        Duration remaining() throws IOException {
            interrupted();
            long left = nanos - (System.nanoTime() - start);
            if (left <= 0) throw new java.net.SocketTimeoutException("resume deadline expired");
            return Duration.ofNanos(left);
        }
    }
}
