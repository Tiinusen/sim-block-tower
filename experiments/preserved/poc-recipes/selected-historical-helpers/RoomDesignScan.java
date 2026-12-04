package com.simblocktower.core;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Instant;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.TowerWorld.*;

/** Read-only design export. Coordinates are always X, Y, Z and all cells are explicit. */
public final class RoomDesignScan {
    private RoomDesignScan(){}
    public record Area(String kind,int floor,int leftX,int width,int originalFloors,boolean entrance,UUID roomId){
        public Area {if(width<1||width>64||originalFloors<1)throw new IllegalArgumentException("Invalid room scan dimensions");}
    }
    public record Sample(String state,boolean glass,boolean blockEntity){
        public Sample {Objects.requireNonNull(state);}
    }
    @FunctionalInterface public interface Reader {Sample read(Pos p);}
    public static Area select(Tower t,Pos marker){
        int floor=Geometry.floorAt(t.core.y(),marker.y());
        int localZ=marker.z()-t.frontZ();
        if(floor<Geometry.MIN_BASEMENT_FLOOR||floor>=t.maxFloors||!(localZ==-1||localZ==14||localZ==15||localZ==17))
            throw new IllegalArgumentException("Place Debug Block in corridor Z14/15 or just outside facade Z-1/17");
        if(floor==0&&Math.abs((long)marker.x()-t.core.x())<=t.entranceHalfWidth)
            return new Area("ENTRANCE",0,t.core.x()-t.entranceHalfWidth,2*t.entranceHalfWidth+1,1,true,null);
        var rooms=t.rooms.values().stream().filter(r->r.floor==floor&&marker.x()>=r.leftX&&marker.x()<=r.rightX()).toList();
        var established=rooms.stream().filter(r->r.everActive||r.status==Status.ACTIVE).toList();
        if(!established.isEmpty())rooms=established;
        if(rooms.size()!=1)throw new IllegalArgumentException(rooms.isEmpty()?"No registered room at this X/floor. Build a Room Block blueprint first or use /room-scan-area":"Ambiguous room boundary: place Debug Block closer to the room centre");
        Room r=rooms.get(0);
        return new Area(r.kind.name(),floor,r.leftX,r.kind.width,r.kind.originalFloors,false,r.id);
    }
    public static Area manual(Tower t,RoomTemplate.Kind kind,int floor,int left){
        if(!kind.availableToBuild()||floor<Geometry.MIN_BASEMENT_FLOOR||floor>=t.maxFloors||left<t.minX||(long)left+kind.width-1>t.maxX)
            throw new IllegalArgumentException("Scan area must be within your tower and use an available room type");
        if(floor==0&&left<=t.core.x()+t.entranceHalfWidth&&(long)left+kind.width-1>=t.core.x()-t.entranceHalfWidth)
            throw new IllegalArgumentException("Use Debug Block for entrance scan");
        return new Area(kind.name(),floor,left,kind.width,kind.originalFloors,false,null);
    }
    /** A purely decorative CUSTOM room has no tenant, rent or activation
     * requirements. Its X width is chosen by the builder rather than forced
     * into a fixed enum-ordinal room type. No structural reservation is made. */
    public static Area custom(Tower t,int floor,int leftX,int width){
        if(floor<0||floor>=t.maxFloors||width<3||width>64
            ||leftX<t.minX||(long)leftX+width-1>t.maxX)
            throw new IllegalArgumentException("Custom room bounds must be inside purchased columns/floors");
        if(floor==0&&leftX<=t.core.x()+t.entranceHalfWidth
            &&(long)leftX+width-1>=t.core.x()-t.entranceHalfWidth)
            throw new IllegalArgumentException("Custom room cannot replace the lobby entrance");
        return new Area("CUSTOM",floor,leftX,width,1,false,null);
    }
    /** Content-only, position-independent blueprint. Only interior room
     * cells are exported. The lower deck, upper roof, front and rear facades
     * and shared corridor are Shell/circulation-owned, not room furniture.
     * An imported room design must never overwrite those protected surfaces.
     * No world/player UUID, NBT, or timestamps enter the fingerprint.
     */
    public static String normalizedVariant(Tower t,Area area,Reader reader){
        if(area.leftX<t.minX||(long)area.leftX+area.width-1>t.maxX)
            throw new IllegalArgumentException("Design extends beyond purchased land");
        int y0=Geometry.floorY(t.core.y(),area.floor),z0=t.frontZ();
        StringBuilder out=new StringBuilder(170000);
        out.append("{\n  \"schema\":\"simblocktower-room-variant-v2\",\n  \"kind\":")
            .append(q(area.kind)).append(",\n  \"width\":").append(area.width)
            .append(",\n  \"floors\":").append(area.originalFloors)
            .append(",\n  \"cells\":[\n");
        boolean first=true;
        for(int x=0;x<area.width;x++)for(int y=0;y<area.originalFloors*Geometry.FLOOR_PITCH;y++)for(int z=0;z<Geometry.DEPTH;z++){
            // Structural deck/roof, front/rear facades and the two-lane
            // corridor belong to Shell. Save only cells a room may furnish.
            int localY=y%Geometry.FLOOR_PITCH;
            if(localY==0||localY==Geometry.FLOOR_PITCH-1||z==0||z>=14)continue;
            Pos p=new Pos(area.leftX+x,y0+y,z0+z);
            Sample sample=reader.read(p);
            if(!first)out.append(",\n");first=false;
            out.append("    {").append("\"x\":").append(x)
                .append(",\"y\":").append(y)
                .append(",\"z\":").append(z)
                .append(",\"state\":").append(q(sample.state))
                // State only, intentionally never block-entity NBT.
                .append('}');
        }
        return out.append("\n  ]\n}\n").toString();
    }
    /** Save a shareable copy with stable SHA-256 deduplication within its
     * category. Name changes cannot create duplicate geometry. Never read
     * untrusted file paths from player-supplied labels. */
    public static synchronized Path saveVariant(Path root,Tower t,Area area,String label,Reader reader)throws IOException{
        String name=label.strip();
        if(name.isEmpty()||name.length()>80||name.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("Design name must be 1..80 printable characters");
        String text=normalizedVariant(t,area,reader);
        String digest;
        try{
            byte[] bytes=MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            digest=HexFormat.of().formatHex(bytes);
        }catch(NoSuchAlgorithmException impossible){throw new IllegalStateException(impossible);}
        String category=area.kind.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]","_");
        Path folder=root.resolve(category);Files.createDirectories(folder);
        // Reuse an existing identical design, including across user names.
        try(var files=Files.list(folder)){
            var duplicate=files.filter(Files::isRegularFile).filter(p->p.getFileName().toString().endsWith("_"+digest+".json"))
                .findFirst();
            if(duplicate.isPresent())return duplicate.get();
        }
        String safe=name.replaceAll("[^a-zA-Z0-9_-]","_");
        if(safe.length()>40)safe=safe.substring(0,40);
        Path dest=folder.resolve(safe+"_"+digest+".json");
        Path tmp=Files.createTempFile(folder,"variant-",".tmp");
        try{
            Files.writeString(tmp,text,StandardCharsets.UTF_8);
            try{Files.move(tmp,dest,StandardCopyOption.ATOMIC_MOVE);}
            catch(AtomicMoveNotSupportedException ex){Files.move(tmp,dest);}
            return dest.toAbsolutePath();
        }finally{Files.deleteIfExists(tmp);}
    }
    private static String render(Tower t,Area area,String label,Reader reader){
        String clean=label.strip();
        if(clean.isEmpty()||clean.length()>100||clean.chars().anyMatch(Character::isISOControl))throw new IllegalArgumentException("Label must be 1..100 printable characters");
        if(area.leftX<t.minX||(long)area.leftX+area.width-1>t.maxX)throw new IllegalArgumentException("Scan extends outside owned columns");
        int y0=Geometry.floorY(t.core.y(),area.floor),z0=t.frontZ();
        StringBuilder out=new StringBuilder(160000);
        out.append("{\n  \"schema\":\"simblocktower-room-scan-v1\",\n  \"modVersion\":\"0.7.36-alpha\",\n  \"kind\":").append(q(area.kind))
            .append(",\n  \"variant\":").append(q(clean)).append(",\n  \"tower\":").append(q(t.name)).append(",\n  \"towerId\":").append(q(t.id.toString()))
            .append(",\n  \"roomId\":").append(area.roomId==null?"null":q(area.roomId.toString()))
            .append(",\n  \"floor\":").append(area.floor).append(",\n  \"originalFloors\":").append(area.originalFloors)
            .append(",\n  \"createdUtc\":").append(q(Instant.now().toString()))
            .append(",\n  \"origin\": [").append(area.leftX).append(',').append(y0).append(',').append(z0).append("],\n  \"dimensions\": [").append(area.width).append(",5,17],\n  \"cells\": [\n");
        boolean first=true;
        for(int x=0;x<area.width;x++)for(int y=0;y<5;y++)for(int z=0;z<17;z++){
            Pos at=new Pos(area.leftX+x,y0+y,z0+z);
            String excluded=!area.entrance&&z>=14?(z==16?"shared_rear_facade":"shared_corridor"):null;
            Sample sample=null;
            if(excluded==null){sample=reader.read(at);if(!area.entrance&&z==0&&y>=1&&y<=3&&sample.glass)excluded="shared_front_glass";}
            if(!first)out.append(",\n");first=false;
            out.append("    {\"x\":").append(x).append(",\"y\":").append(y).append(",\"z\":").append(z);
            if(excluded!=null)out.append(",\"excluded\":").append(q(excluded));
            else out.append(",\"state\":").append(q(sample.state)).append(",\"blockEntity\":").append(sample.blockEntity);
            out.append('}');
        }
        out.append("\n  ]\n}\n");
        return out.toString();
    }
    /** Session log in JSON Lines format; complete scan per line, append only. */
    public static synchronized void resetSessionLog(Path file)throws IOException{
        Files.createDirectories(file.toAbsolutePath().getParent());
        Files.writeString(file,"",StandardCharsets.UTF_8,StandardOpenOption.CREATE,StandardOpenOption.TRUNCATE_EXISTING);
    }
    public static synchronized Path appendSessionLog(Path file,Tower t,Area area,String label,Reader reader)throws IOException{
        String record=render(t,area,label,reader).replace("\n","")+"\n";
        Files.createDirectories(file.toAbsolutePath().getParent());
        Files.writeString(file,record,StandardCharsets.UTF_8,StandardOpenOption.CREATE,StandardOpenOption.APPEND);
        return file.toAbsolutePath();
    }
    /** Retained for historical/offline tools, not used by the live scanner. */
    public static Path write(Path directory,Tower t,Area area,String label,Reader reader)throws IOException{
        String out=render(t,area,label,reader);
        Files.createDirectories(directory);
        String safe=label.strip().replaceAll("[^a-zA-Z0-9_-]","_");
        if(safe.length()>48)safe=safe.substring(0,48);
        Path target=directory.resolve(area.kind.toLowerCase(Locale.ROOT)+"_f"+area.floor+"_"+safe+"_"+UUID.randomUUID()+".json");
        Path temp=Files.createTempFile(directory,"scan-",".tmp");
        try{Files.writeString(temp,out,StandardCharsets.UTF_8);try{Files.move(temp,target,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException ex){Files.move(temp,target);}return target;}
        finally{Files.deleteIfExists(temp);}
    }
    private static String q(String s){
        StringBuilder b=new StringBuilder("\"");
        for(int i=0;i<s.length();i++){char ch=s.charAt(i);switch(ch){case '"'->b.append("\\\"");case '\\'->b.append("\\\\");case '\n'->b.append("\\n");case '\r'->b.append("\\r");case '\t'->b.append("\\t");default->{if(ch<32)b.append(String.format("\\u%04x",(int)ch));else b.append(ch);}}}
        return b.append('"').toString();
    }
}
