// SPDX-License-Identifier: Apache-2.0
package io.touchbud.legacyadb;

import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/**
 * JVM filesystem reference endpoint for qualification and cooperating agents.
 * NOT an ADB shell adapter. Use a private, trusted directory, exclusively owned by
 * one endpoint process, with no external writers or symlink changes. A real agent
 * must authenticate and authorize the endpoint/destination before invoking it.
 * Filesystem I/O is cooperative, not forcibly interruptible; no power-loss durability claim.
 */
public final class FileStagingEndpoint implements ResumableTransfer.Endpoint {
    private final Path root, destination;
    private final String endpointId, destinationId;
    private final boolean allowReplace;

    public FileStagingEndpoint(Path privateRoot, String endpointId, String destinationId,
                               boolean allowReplace) throws IOException {
        // Manifest validates the identifier grammar without accepting filesystem paths.
        new ResumableTransfer.Manifest(java.util.UUID.randomUUID(), endpointId, destinationId,
                0, ResumableTransfer.DEFAULT_CHUNK, ResumableTransfer.hash(new byte[0]), java.util.List.of());
        this.root = privateRoot.toRealPath();
        if (!Files.isDirectory(root, NOFOLLOW_LINKS)) throw new IOException("private root must be a directory");
        this.endpointId = endpointId;
        this.destinationId = destinationId;
        this.destination = root.resolve("published-" + destinationId);
        this.allowReplace = allowReplace;
    }

    private Path session(ResumableTransfer.Manifest m) throws IOException {
        if (!endpointId.equals(m.endpointId()) || !destinationId.equals(m.destinationId()))
            throw new IOException("endpoint or destination mismatch");
        return root.resolve("stage-" + m.session());
    }

    private Path checkedSession(ResumableTransfer.Manifest m) throws IOException {
        Path dir = session(m);
        if (!Files.isDirectory(dir, NOFOLLOW_LINKS)
                || !Files.isRegularFile(dir.resolve("manifest"), NOFOLLOW_LINKS)
                || !m.equals(ResumableTransfer.load(dir.resolve("manifest"))))
            throw new IOException("unknown or conflicting session");
        return dir;
    }

    private static Path chunk(Path dir, int index) { return dir.resolve("chunk-" + index); }

    private static String hashFile(Path file, long expectedSize, ResumableTransfer.Deadline deadline)
            throws IOException {
        if (!Files.isRegularFile(file, NOFOLLOW_LINKS) || Files.size(file) != expectedSize) return "";
        MessageDigest digest = ResumableTransfer.digest();
        try (InputStream in = Files.newInputStream(file)) {
            byte[] buf = new byte[65536];
            long total = 0;
            for (int n; (n = in.read(buf)) != -1;) {
                deadline.remaining();
                total += n;
                if (total > expectedSize) return "";
                digest.update(buf, 0, n);
            }
            return total == expectedSize ? ResumableTransfer.hex(digest.digest()) : "";
        }
    }

    private boolean matchesPublished(ResumableTransfer.Manifest m, ResumableTransfer.Deadline deadline)
            throws IOException {
        return m.sha256().equals(hashFile(destination, m.size(), deadline));
    }

    @Override public synchronized ResumableTransfer.Publication open(ResumableTransfer.Manifest m,
            Duration remaining) throws IOException {
        var deadline = new ResumableTransfer.Deadline(remaining);
        Path dir = session(m);
        deadline.remaining();
        if (Files.exists(dir, NOFOLLOW_LINKS)) checkedSession(m);
        if (matchesPublished(m, deadline)) return ResumableTransfer.Publication.COMMITTED;
        // Atomic publication without replacement is not portable with ATOMIC_MOVE.
        // Require explicit replacement policy even if a destination does not yet exist.
        if (!allowReplace) throw new IOException("atomic replace policy not approved");
        if (Files.exists(destination, NOFOLLOW_LINKS) && !Files.isRegularFile(destination, NOFOLLOW_LINKS))
            throw new IOException("destination is not a regular file");
        long missing = 0;
        for (int i = 0; i < m.chunks().size(); i++) {
            deadline.remaining();
            Path file = chunk(dir, i);
            if (!Files.isRegularFile(file, NOFOLLOW_LINKS) || Files.size(file) != m.length(i))
                missing += m.length(i);
        }
        // Reserve room for assembly, missing chunks, and one temporary chunk replacement.
        // Android core-library desugaring does not implement Files.getFileStore()
        // on older releases (SecurityException: getFileStore). The default local
        // filesystem supports File.getUsableSpace() on all supported Android hosts.
        // Preserve the NIO capacity query for non-default filesystem providers.
        long usable;
        if (root.getFileSystem().equals(FileSystems.getDefault())) {
            usable = root.toFile().getUsableSpace();
        } else {
            usable = Files.getFileStore(root).getUsableSpace();
        }
        // Zero/unknown capacity fails closed; never skip the reservation check.
        if (usable < m.size() + missing + m.chunkSize())
            throw new IOException("insufficient staging space");
        if (!Files.exists(dir, NOFOLLOW_LINKS)) {
            Files.createDirectory(dir);
            ResumableTransfer.save(m, dir.resolve("manifest"));
        }
        return ResumableTransfer.Publication.STAGING;
    }

    @Override public synchronized Optional<String> chunkHash(ResumableTransfer.Manifest m, int index,
            Duration remaining) throws IOException {
        var deadline = new ResumableTransfer.Deadline(remaining);
        int size = m.length(index);
        String hash = hashFile(chunk(checkedSession(m), index), size, deadline);
        return hash.isEmpty() ? Optional.empty() : Optional.of(hash);
    }

    @Override public synchronized void putChunk(ResumableTransfer.Manifest m, int index, byte[] bytes,
            Duration remaining) throws IOException {
        var deadline = new ResumableTransfer.Deadline(remaining);
        Objects.requireNonNull(bytes, "bytes");
        if (bytes.length != m.length(index) || !ResumableTransfer.hash(bytes).equals(m.chunks().get(index)))
            throw new IOException("chunk differs from manifest");
        Path dir = checkedSession(m);
        Path temp = Files.createTempFile(dir, ".chunk-", ".tmp");
        try {
            deadline.remaining();
            Files.write(temp, bytes);
            if (!m.chunks().get(index).equals(hashFile(temp, bytes.length, deadline)))
                throw new IOException("temporary chunk verification failed");
            deadline.remaining();
            Files.move(temp, chunk(dir, index), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(temp); }
    }

    @Override public synchronized void commit(ResumableTransfer.Manifest m, Duration remaining)
            throws IOException {
        var deadline = new ResumableTransfer.Deadline(remaining);
        Path dir = checkedSession(m);
        if (matchesPublished(m, deadline)) return;
        if (!allowReplace) throw new IOException("atomic replace policy not approved");
        if (Files.exists(destination, NOFOLLOW_LINKS) && !Files.isRegularFile(destination, NOFOLLOW_LINKS))
            throw new IOException("destination is not a regular file");
        Path temp = Files.createTempFile(root, ".assembly-", ".tmp");
        try {
            try (OutputStream out = Files.newOutputStream(temp)) {
                for (int i = 0; i < m.chunks().size(); i++) {
                    deadline.remaining();
                    Path part = chunk(dir, i);
                    if (!Files.isRegularFile(part, NOFOLLOW_LINKS) || Files.size(part) != m.length(i))
                        throw new IOException("missing or invalid chunk " + i);
                    byte[] bytes = Files.readAllBytes(part);
                    if (bytes.length != m.length(i) || !ResumableTransfer.hash(bytes).equals(m.chunks().get(i)))
                        throw new IOException("corrupt chunk " + i);
                    out.write(bytes);
                }
            }
            if (!m.sha256().equals(hashFile(temp, m.size(), deadline)))
                throw new IOException("assembled SHA-256 mismatch");
            deadline.remaining();
            // Fail closed on filesystems without atomic move support. Never fall back to copy.
            Files.move(temp, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(temp); }
    }

    /** Explicit cleanup after publication. Does not delete the destination or unrelated files. */
    public synchronized void cleanupCommitted(ResumableTransfer.Manifest m, Duration remaining) throws IOException {
        var deadline = new ResumableTransfer.Deadline(remaining);
        if (!matchesPublished(m, deadline)) throw new IOException("publication not verified");
        Path dir = session(m);
        if (!Files.exists(dir, NOFOLLOW_LINKS)) return;
        checkedSession(m);
        for (int i = 0; i < m.chunks().size(); i++) {
            deadline.remaining();
            Files.deleteIfExists(chunk(dir, i));
        }
        // Refuse to delete a directory containing unknown artifacts.
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(dir)) {
            for (Path entry : entries)
                if (!entry.equals(dir.resolve("manifest"))) throw new IOException("unknown staging artifact retained");
        }
        deadline.remaining();
        Files.delete(dir.resolve("manifest"));
        Files.delete(dir);
    }
}
