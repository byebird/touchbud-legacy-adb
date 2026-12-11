// SPDX-License-Identifier: Apache-2.0
package io.touchbud.legacyadb;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.IOException;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ResumableTransferTest {
    @TempDir Path temp;
    private static final Duration LIMIT = Duration.ofSeconds(30);
    private static final int CHUNK = 65536;
    private static final ResumableTransfer.Observer QUIET = (bytes, total, reused, sent) -> {};

    private Path source() throws IOException {
        byte[] bytes = new byte[3 * CHUNK + 17];
        new Random(42).nextBytes(bytes);
        return Files.write(temp.resolve("source.bin"), bytes);
    }

    private ResumableTransfer.Manifest manifest(Path source) throws IOException {
        return ResumableTransfer.prepare(source, "fixture", "poster", CHUNK);
    }

    private FileStagingEndpoint endpoint() throws IOException {
        Path root = temp.resolve("remote");
        Files.createDirectories(root);
        return new FileStagingEndpoint(root, "fixture", "poster", true);
    }

    private Path published() { return temp.resolve("remote/published-poster"); }

    private static class DropAfterChunk implements ResumableTransfer.Endpoint {
        final ResumableTransfer.Endpoint delegate;
        final int cut;
        DropAfterChunk(ResumableTransfer.Endpoint delegate, int cut) {
            this.delegate = delegate; this.cut = cut;
        }
        public ResumableTransfer.Publication open(ResumableTransfer.Manifest m, Duration d) throws IOException {
            return delegate.open(m, d);
        }
        public Optional<String> chunkHash(ResumableTransfer.Manifest m, int i, Duration d) throws IOException {
            return delegate.chunkHash(m, i, d);
        }
        public void putChunk(ResumableTransfer.Manifest m, int i, byte[] bytes, Duration d) throws IOException {
            delegate.putChunk(m, i, bytes, d);
            if (i == cut) throw new java.net.SocketException("simulated disconnect after persisted chunk");
        }
        public void commit(ResumableTransfer.Manifest m, Duration d) throws IOException {
            delegate.commit(m, d);
        }
    }

    @Test void resumesAfterLostAcknowledgementAndNewEndpointInstance() throws Exception {
        Path source = source();
        var m = manifest(source);
        Path checkpoint = temp.resolve("checkpoint");
        ResumableTransfer.save(m, checkpoint);
        var first = endpoint();
        byte[] old = {1, 2, 3};
        Files.write(published(), old);
        assertThrows(IOException.class, () -> ResumableTransfer.upload(source, m,
                new DropAfterChunk(first, 1), LIMIT, QUIET));
        assertArrayEquals(old, Files.readAllBytes(published()));
        var resumed = ResumableTransfer.load(checkpoint);
        assertEquals(m, resumed);
        var second = endpoint();
        var result = ResumableTransfer.upload(source, resumed, second, LIMIT, QUIET);
        assertEquals(2, result.reusedChunks());
        assertEquals(2, result.sentChunks());
        assertEquals(m.size(), result.verifiedBytes());
        assertArrayEquals(Files.readAllBytes(source), Files.readAllBytes(published()));
        assertTrue(ResumableTransfer.upload(source, resumed, second, LIMIT, QUIET).alreadyCommitted());
        second.cleanupCommitted(m, LIMIT);
        assertFalse(Files.exists(temp.resolve("remote/stage-" + m.session())));
        assertTrue(Files.exists(published()));
    }

    @Test void revalidatesCorruptedChunkInsteadOfTrustingCheckpoint() throws Exception {
        Path source = source();
        var m = manifest(source);
        var e = endpoint();
        assertThrows(IOException.class, () -> ResumableTransfer.upload(source, m,
                new DropAfterChunk(e, 1), LIMIT, QUIET));
        Files.write(temp.resolve("remote/stage-" + m.session() + "/chunk-0"), new byte[CHUNK]);
        var result = ResumableTransfer.upload(source, m, endpoint(), LIMIT, QUIET);
        assertEquals(1, result.reusedChunks());
        assertEquals(3, result.sentChunks());
        assertArrayEquals(Files.readAllBytes(source), Files.readAllBytes(published()));
    }

    @Test void changedSourceAndWrongTargetAreRejectedBeforePublication() throws Exception {
        Path source = source();
        var m = manifest(source);
        var e = endpoint();
        var wrong = new FileStagingEndpoint(temp.resolve("remote"), "other", "poster", true);
        assertThrows(IOException.class, () -> ResumableTransfer.upload(source, m, wrong, LIMIT, QUIET));
        byte[] data = Files.readAllBytes(source);
        data[0] ^= 1;
        Files.write(source, data);
        assertThrows(IOException.class, () -> ResumableTransfer.upload(source, m, e, LIMIT, QUIET));
        assertFalse(Files.exists(published()));
        assertFalse(Files.exists(temp.resolve("remote/stage-" + m.session())));
    }

    @Test void lostCommitResponseIsReconciledWithoutResending() throws Exception {
        Path source = source();
        var m = manifest(source);
        var e = endpoint();
        var broken = new DropAfterChunk(e, -1) {
            @Override public void commit(ResumableTransfer.Manifest manifest, Duration d) throws IOException {
                super.commit(manifest, d);
                throw new java.net.SocketException("simulated lost commit response");
            }
        };
        assertThrows(IOException.class, () -> ResumableTransfer.upload(source, m, broken, LIMIT, QUIET));
        var result = ResumableTransfer.upload(source, m, endpoint(), LIMIT, QUIET);
        assertTrue(result.alreadyCommitted());
        assertEquals(0, result.sentChunks());
        assertArrayEquals(Files.readAllBytes(source), Files.readAllBytes(published()));
    }

    @Test void rejectsInvalidCheckpointAndUnapprovedReplacement() throws Exception {
        Path source = source();
        var m = manifest(source);
        endpoint();
        var noReplace = new FileStagingEndpoint(temp.resolve("remote"), "fixture", "poster", false);
        assertThrows(IOException.class, () -> ResumableTransfer.upload(source, m, noReplace, LIMIT, QUIET));
        Path checkpoint = Files.write(temp.resolve("broken"), new byte[20]);
        assertThrows(IOException.class, () -> ResumableTransfer.load(checkpoint));
        assertFalse(Files.exists(published()));
    }

    @Test void commitRefusesMissingChunkAndKeepsExistingDestination() throws Exception {
        Path source = source();
        var m = manifest(source);
        var e = endpoint();
        byte[] old = {7, 8};
        Files.write(published(), old);
        e.open(m, LIMIT);
        assertThrows(IOException.class, () -> e.commit(m, LIMIT));
        assertArrayEquals(old, Files.readAllBytes(published()));
    }
}
