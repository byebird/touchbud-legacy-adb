// SPDX-License-Identifier: Apache-2.0
package io.touchbud.legacyadb.tester;

import io.touchbud.legacyadb.ResumableTransfer;
import io.touchbud.legacyadb.FileStagingEndpoint;
import java.io.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;

final class ResumeQualification {
    interface Reporter { void line(String line); }
    private static final Duration LIMIT=Duration.ofMinutes(2);
    private static final int CHUNK=1024*1024;
    private static final ResumableTransfer.Observer QUIET=(v,t,r,s)->{};
    private static void require(boolean value) throws IOException {
        if(!value) throw new IOException("Unexpected resume test result");
    }

    static void run(File cache, Reporter report) throws IOException {
        Path root=Files.createTempDirectory(cache.toPath(),"resume-test-");
        Path source=root.resolve("source.bin"), checkpoint=root.resolve("checkpoint");
        Path remote=Files.createDirectory(root.resolve("remote"));
        Path published=remote.resolve("published-poster");
        ResumableTransfer.Manifest manifest=null;
        FileStagingEndpoint endpoint=null;
        try {
            byte[] data=new byte[3*CHUNK+17];
            new Random(23).nextBytes(data);
            Files.write(source,data);
            manifest=ResumableTransfer.prepare(source,"local-fixture","poster",CHUNK);
            ResumableTransfer.save(manifest,checkpoint);
            byte[] old={1,2,3};
            Files.write(published,old);
            endpoint=new FileStagingEndpoint(remote,"local-fixture","poster",true);
            final FileStagingEndpoint first=endpoint;
            ResumableTransfer.Endpoint interrupted=new ResumableTransfer.Endpoint(){
                public ResumableTransfer.Publication open(ResumableTransfer.Manifest m,Duration d)throws IOException{
                    return first.open(m,d);
                }
                public Optional<String> chunkHash(ResumableTransfer.Manifest m,int i,Duration d)throws IOException{
                    return first.chunkHash(m,i,d);
                }
                public void putChunk(ResumableTransfer.Manifest m,int i,byte[] b,Duration d)throws IOException{
                    first.putChunk(m,i,b,d);
                    if(i==1)throw new SimulatedDisconnect();
                }
                public void commit(ResumableTransfer.Manifest m,Duration d)throws IOException{
                    first.commit(m,d);
                }
            };
            boolean stopped=false;
            try { ResumableTransfer.upload(source,manifest,interrupted,LIMIT,QUIET); }
            catch(SimulatedDisconnect expected){stopped=true;}
            require(stopped);
            require(Arrays.equals(old,Files.readAllBytes(published)));
            report.line("PASS: simulated disconnect after two stored chunks; existing destination unchanged");
            var resumed=ResumableTransfer.load(checkpoint);
            require(manifest.equals(resumed));
            endpoint=new FileStagingEndpoint(remote,"local-fixture","poster",true);
            var result=ResumableTransfer.upload(source,resumed,endpoint,LIMIT,
                (verified,total,reused,sent)->report.line("Verified "+verified+"/"+total+" bytes; reused="+reused+" sent="+sent));
            require(result.reusedChunks()==2 && result.sentChunks()==2);
            require(Arrays.equals(data,Files.readAllBytes(published)));
            report.line("PASS: resumed with two reused chunks, two newly sent chunks; full file matches");
            require(ResumableTransfer.upload(source,resumed,endpoint,LIMIT,QUIET).alreadyCommitted());
            report.line("PASS: already committed publication reconciled");
            endpoint.cleanupCommitted(resumed,LIMIT);
            require(!Files.exists(remote.resolve("stage-"+resumed.session())));
            report.line("PASS: scoped staging cleanup");
        } finally {
            // The test creates a fresh app-private directory. Delete only known fixture artifacts;
            // leave an uncommitted staging directory intact for diagnosis.
            Files.deleteIfExists(checkpoint);
            Files.deleteIfExists(source);
            Files.deleteIfExists(published);
            try { Files.deleteIfExists(remote); }
            catch(DirectoryNotEmptyException ignored){ report.line("Uncommitted fixture staging retained"); }
            try { Files.deleteIfExists(root); }
            catch(DirectoryNotEmptyException ignored){ }
        }
    }

    private static final class SimulatedDisconnect extends IOException {
        private static final long serialVersionUID=1L;
    }
}
