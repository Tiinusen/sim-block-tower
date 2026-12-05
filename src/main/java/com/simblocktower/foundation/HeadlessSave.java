package com.simblocktower.foundation;

import com.simblocktower.foundation.journal.FileJournal;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.function.Consumer;

/** Managed, exclusively owned headless save directory. Offline generation cutover only.
 * All writers must use this lifecycle. No automatic fallback to an older generation on corruption.
 * Requires atomic rename and directory force; unsupported filesystems fail closed. */
public final class HeadlessSave implements AutoCloseable {
    enum Stage { CANDIDATE_WRITTEN, CANDIDATE_VERIFIED, POINTER_REPLACED }
    public record Rotation(long baseSequence,long verifiedSequence,long previousBytes,long activeBytes) {}
    private record Pointer(UUID save,UUID generation) {}
    private final Path directory, pointerPath;
    private final UUID identity;
    private final FileChannel lockChannel;
    private final FileLock lock;
    private Pointer pointer;
    private SimulationRoot active;
    private boolean closed,failed;

    public HeadlessSave(Path directory,UUID identity)throws IOException{
        Files.createDirectories(directory);this.directory=directory.toRealPath();this.identity=Objects.requireNonNull(identity);
        pointerPath=this.directory.resolve("CURRENT");
        lockChannel=FileChannel.open(this.directory.resolve("save.lock"),StandardOpenOption.CREATE,StandardOpenOption.WRITE);
        FileLock acquired=null;
        try{
            acquired=lockChannel.tryLock();if(acquired==null)throw new IOException("save directory already owned");
            lock=acquired;
            if(Files.exists(pointerPath,LinkOption.NOFOLLOW_LINKS)){pointer=readPointer();forceDirectory();}else initialize();
        }catch(IOException|RuntimeException e){if(acquired!=null)acquired.release();lockChannel.close();throw e;}
    }
    private Pointer readPointer()throws IOException{
        if(!Files.isRegularFile(pointerPath,LinkOption.NOFOLLOW_LINKS)||Files.size(pointerPath)>256)throw new IOException("invalid CURRENT length");
        String[] parts=Files.readString(pointerPath,StandardCharsets.UTF_8).split("\n",-1);
        if(parts.length!=4||!parts[0].equals("SBT-HEADLESS-1")||!parts[3].isEmpty())throw new IOException("invalid CURRENT schema");
        Pointer p=new Pointer(UUID.fromString(parts[1]),UUID.fromString(parts[2]));
        if(!identity.equals(p.save()))throw new IOException("save identity mismatch");
        requireGeneration(p);return p;
    }
    private void initialize()throws IOException{
        // Missing CURRENT in a nonempty directory is not permission to start over.
        try(var files=Files.list(directory)){
            if(files.anyMatch(p->!p.getFileName().toString().equals("save.lock")))throw new IOException("CURRENT missing; operator recovery required");
        }
        var p=new Pointer(identity,UUID.randomUUID());
        try(var root=new SimulationRoot(new FileJournal(path(p)),new Random(),identity)){}
        forceDirectory();publish(p,stage->{});pointer=p;
    }
    private Path path(Pointer p){return directory.resolve("generation-"+p.generation()+".journal");}
    private void requireGeneration(Pointer p)throws IOException{
        Path file=path(p);if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)==0)throw new IOException("selected generation missing/empty; no automatic fallback");
    }
    private void requireIdle(){if(closed||failed||active!=null)throw new IllegalStateException("save unavailable or active root must close first");}
    public Path activePath(){if(closed||failed)throw new IllegalStateException("save unavailable");return path(pointer);}
    public SimulationRoot openRoot()throws IOException{
        requireIdle();requireGeneration(pointer);
        active=new SimulationRoot(new FileJournal(path(pointer)),new Random(),identity);return active;
    }
    /** Caller must stop/drain any runtime lane before closing. */
    public void closeRoot()throws IOException{
        if(active==null)throw new IllegalStateException("no active root");
        active.close();active=null;
    }
    public Rotation rotate()throws IOException{return rotate(stage->{});}
    Rotation rotate(Consumer<Stage> fault)throws IOException{
        requireIdle();requireGeneration(pointer);
        try{return performRotation(fault);}catch(IOException|RuntimeException e){failed=true;throw e;}
    }
    private Rotation performRotation(Consumer<Stage> fault)throws IOException{
        var candidate=new Pointer(identity,UUID.randomUUID());long base;
        try(var source=new SimulationRoot(new FileJournal(path(pointer)),new Random(),identity)){
            base=source.sequence();source.exportCheckpoint(path(candidate));
        }
        fault.accept(Stage.CANDIDATE_WRITTEN);
        long verified;
        try(var restored=new SimulationRoot(new FileJournal(path(candidate)),new Random(),identity)){
            verified=restored.sequence();if(verified!=Math.addExact(base,1))throw new IOException("checkpoint sequence mismatch");
        }
        fault.accept(Stage.CANDIDATE_VERIFIED);
        forceDirectory();long oldSize=Files.size(path(pointer)),newSize=Files.size(path(candidate));
        publish(candidate,fault);pointer=candidate;return new Rotation(base,verified,oldSize,newSize);
    }
    private void publish(Pointer p,Consumer<Stage> fault)throws IOException{
        Path temp=Files.createTempFile(directory,".current-",".tmp");
        try{
            byte[] data=("SBT-HEADLESS-1\n"+p.save()+"\n"+p.generation()+"\n").getBytes(StandardCharsets.UTF_8);
            try(var channel=FileChannel.open(temp,StandardOpenOption.WRITE)){
                var bytes=ByteBuffer.wrap(data);while(bytes.hasRemaining())channel.write(bytes);channel.force(true);
            }
            Files.move(temp,pointerPath,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            fault.accept(Stage.POINTER_REPLACED);forceDirectory();
        }finally{Files.deleteIfExists(temp);}
    }
    private void forceDirectory()throws IOException{
        try(var channel=FileChannel.open(directory,StandardOpenOption.READ)){channel.force(true);}
    }
    @Override public void close()throws IOException{
        if(active!=null)throw new IllegalStateException("close active root first");
        if(!closed){closed=true;try{lock.release();}finally{lockChannel.close();}}
    }
}
