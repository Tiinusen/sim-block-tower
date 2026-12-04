package com.simblocktower.core;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.CRC32;

/** Atomic, versioned save for disposable-but-persistent tower test travellers.
 * The Minecraft entity itself (position, AI flag and UUID) remains in the
 * vanilla level save. This ledger owns its journey and tower affiliation.
 * An incomplete/corrupt checkpoint is never silently treated as empty. */
public final class VisitorJournal {
    private VisitorJournal() {}
    private static final int MAGIC=0x5342564a; // SBVJ
    private static final int VERSION=1;
    private static final int MAX_RECORDS=2_000_000;
    private static final int MAX_BYTES=128*1024*1024;

    public record Traveller(UUID id,UUID tower,boolean staff,boolean evacuate,
                            int goalFloor,int goalX,boolean inLift,UUID stair,boolean stairUp) {}
    public record Count(UUID tower,int spawned,int arrived,int outside,int released,int deaths) {}
    public record Snapshot(List<Traveller> travellers,List<Count> counters) {
        public Snapshot { travellers=List.copyOf(travellers);counters=List.copyOf(counters); }
    }
    private static void uuid(DataOutput out,UUID id)throws IOException {
        out.writeLong(id.getMostSignificantBits());out.writeLong(id.getLeastSignificantBits());
    }
    private static UUID uuid(DataInput in)throws IOException{return new UUID(in.readLong(),in.readLong());}
    private static byte[] encode(Snapshot s)throws IOException {
        if(s.travellers().size()>MAX_RECORDS||s.counters().size()>MAX_RECORDS)throw new IOException("Visitor journal is unexpectedly large");
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(DataOutputStream out=new DataOutputStream(bytes)){
            out.writeInt(MAGIC);out.writeInt(VERSION);out.writeInt(s.travellers().size());
            Set<UUID> unique=new HashSet<>();
            for(Traveller t:s.travellers()){
                if(!unique.add(t.id()))throw new IOException("Duplicate visitor "+t.id());
                uuid(out,t.id());uuid(out,t.tower());out.writeBoolean(t.staff());out.writeBoolean(t.evacuate());
                out.writeInt(t.goalFloor());out.writeInt(t.goalX());out.writeBoolean(t.inLift());
                out.writeBoolean(t.stair()!=null);if(t.stair()!=null){uuid(out,t.stair());out.writeBoolean(t.stairUp());}
            }
            out.writeInt(s.counters().size());unique.clear();
            for(Count c:s.counters()){
                if(!unique.add(c.tower()))throw new IOException("Duplicate tower counters "+c.tower());
                uuid(out,c.tower());out.writeInt(c.spawned());out.writeInt(c.arrived());out.writeInt(c.outside());out.writeInt(c.released());out.writeInt(c.deaths());
            }
        }
        return bytes.toByteArray();
    }
    public static Snapshot load(Path file)throws IOException {
        if(!Files.exists(file))return new Snapshot(List.of(),List.of());
        byte[] contents=Files.readAllBytes(file);
        if(contents.length<16||contents.length>MAX_BYTES)throw new IOException("Invalid visitor journal size");
        int payloadSize=contents.length-8;
        CRC32 crc=new CRC32();crc.update(contents,0,payloadSize);
        try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(contents))){
            byte[] payload=in.readNBytes(payloadSize);
            long checksum=in.readLong();
            if(crc.getValue()!=checksum)throw new IOException("Visitor journal checksum mismatch");
            try(DataInputStream data=new DataInputStream(new ByteArrayInputStream(payload))){
                if(data.readInt()!=MAGIC||data.readInt()!=VERSION)throw new IOException("Unknown visitor journal format");
                int total=data.readInt();if(total<0||total>MAX_RECORDS)throw new IOException("Invalid visitor count");
                List<Traveller> travelers=new ArrayList<>(total);Set<UUID> unique=new HashSet<>();
                for(int i=0;i<total;i++){
                    UUID id=uuid(data),tower=uuid(data);boolean staff=data.readBoolean(),evacuate=data.readBoolean();
                    int goalFloor=data.readInt(),goalX=data.readInt();boolean inLift=data.readBoolean(),inStair=data.readBoolean();
                    UUID stair=inStair?uuid(data):null;boolean stairUp=inStair&&data.readBoolean();
                    Traveller t=new Traveller(id,tower,staff,evacuate,goalFloor,goalX,inLift,stair,stairUp);
                    if(!unique.add(t.id()))throw new IOException("Duplicate visitor UUID");travelers.add(t);
                }
                total=data.readInt();if(total<0||total>MAX_RECORDS)throw new IOException("Invalid tower counter count");
                List<Count> counters=new ArrayList<>(total);unique.clear();
                for(int i=0;i<total;i++){
                    Count c=new Count(uuid(data),data.readInt(),data.readInt(),data.readInt(),data.readInt(),data.readInt());
                    if(!unique.add(c.tower()))throw new IOException("Duplicate tower UUID");counters.add(c);
                }
                if(data.available()!=0)throw new IOException("Trailing visitor journal content");
                return new Snapshot(travelers,counters);
            }
        }catch(EOFException ex){throw new IOException("Truncated visitor journal",ex);}
    }
    public static void save(Path file,Snapshot snapshot)throws IOException {
        byte[] payload=encode(snapshot);
        CRC32 crc=new CRC32();crc.update(payload);
        Files.createDirectories(file.getParent());Path tmp=file.resolveSibling(file.getFileName()+".tmp");
        try(DataOutputStream out=new DataOutputStream(Files.newOutputStream(tmp))){out.write(payload);out.writeLong(crc.getValue());}
        // Last known-good is preserved if the next save is interrupted or corrupt.
        if(Files.exists(file)){
            // A previous startup may have restored the last good .bak after
            // detecting a torn primary. Never replace that good backup with
            // the corrupt primary on the very next save.
            try{load(file);Files.copy(file,file.resolveSibling(file.getFileName()+".bak"),StandardCopyOption.REPLACE_EXISTING);}
            catch(IOException corruptPrimary){/* keep the known-good .bak */}
        }
        try{Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
        catch(AtomicMoveNotSupportedException ex){Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);}
    }
    public static Snapshot loadWithBackup(Path file)throws IOException {
        try{return load(file);}catch(IOException failure){
            try{return load(file.resolveSibling(file.getFileName()+".bak"));}
            catch(IOException backup){failure.addSuppressed(backup);throw failure;}
        }
    }
}
