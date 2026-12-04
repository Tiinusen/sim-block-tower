import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.*;
import com.simblocktower.core.TowerWorld.*;
import java.nio.file.*;
import java.util.*;

/** Design capture is read-only; legacy catalogue slots and ordinary room geometry stay stable. */
public class RoomDesignScanTest {
    static int checks;
    static void ok(boolean pass,String message){checks++;if(!pass)throw new AssertionError(message);}
    public static void main(String[] args)throws Exception{
        Universe u=new Universe();Tower t=u.create(UUID.randomUUID(),"Design lab",new Pos(0,64,8),-64,1088);
        ok(t.minX==-5&&t.maxX==5&&t.entranceHalfWidth==5,"new entrance eleven columns");
        ok(DesignCatalogue.TREASURY_FIRST==19&&DesignCatalogue.legacyKinds().size()==16,"legacy coin slots fixed");
        ok(DesignCatalogue.rooms().size()==22&&DesignCatalogue.rooms().size()+4<=27,"full new catalogue fits chest");
        for(Kind k:List.of(Kind.HOTEL_SUITE,Kind.HOUSEKEEPING,Kind.CINEMA,Kind.PARTY_HALL,Kind.MEDICAL_CENTER,Kind.RECYCLING_CENTER,Kind.PARKING_SPACE,Kind.PARKING_RAMP,Kind.METRO_STATION,Kind.CATHEDRAL))ok(DesignCatalogue.rooms().contains(k),"missing catalogue item "+k);
        ok(PlacementSearch.inspect(u,t,Kind.OFFICE,0,3,0).verdict()==PlacementSearch.Verdict.OCCUPIED,"entrance remains reserved");
        t.minX=-40;t.maxX=50;
        Room r=new Room(UUID.randomUUID(),Kind.CINEMA,5,0);t.rooms.put(r.id,r);r.status=Status.ACTIVE;r.everActive=true;
        var area=RoomDesignScan.select(t,new Pos(10,65,t.frontZ()+14));
        ok(area.kind().equals("CINEMA")&&area.width()==31&&area.originalFloors()==2&&area.roomId().equals(r.id),"exact selected room geometry");
        ok(RoomDesignScan.select(t,new Pos(3,65,t.frontZ()+14)).width()==11,"entrance scan geometry");
        ok(RoomDesignScan.manual(t,Kind.HOTEL_SINGLE,1,-9).width()==4,"unregistered design scan");
        Path dir=Files.createTempDirectory("sbt-room-scan");
        try{
            int[] reads={0};
            var out=RoomDesignScan.write(dir,t,area,"Variant 1 / \"dirty\"",p->{reads[0]++;int z=p.z()-t.frontZ();return new RoomDesignScan.Sample(z==0?"Block{minecraft:glass}":p.y()==65?"Block{minecraft:oak_stairs}[facing=east]":"Block{minecraft:air}",z==0,false);});
            String json=Files.readString(out);
            ok(json.contains("\"dimensions\": [31,5,17]"),"full dimensions");
            ok(json.split("\\\"x\\\":",-1).length-1==31*5*17,"every coordinate explicit");
            ok(json.contains("shared_corridor")&&json.contains("shared_rear_facade")&&json.contains("shared_front_glass"),"shared geometry tagged excluded");
            ok(json.contains("oak_stairs}[facing=east]")&&json.contains("Variant 1 / \\\"dirty\\\""),"state properties and JSON escaping");
            ok(reads[0]==31*5*14,"shared corridor not read");
            var entry=RoomDesignScan.select(t,new Pos(0,65,t.frontZ()+17));
            Path full=RoomDesignScan.write(dir,t,entry,"admin room",p->new RoomDesignScan.Sample("Block{minecraft:air}",false,false));
            ok(!Files.readString(full).contains("excluded")&&Files.readString(full).contains("\"dimensions\": [11,5,17]"),"entrance fully captured");
            ok(!RoomTemplate.layout(Kind.OFFICE,5,64,0).containsValue(Material.FURNITURE),"no obligatory crafting table");
            ok(RoomTemplate.decoratable(t,r,new Pos(6,65,t.frontZ()+1)),"ordinary interior is decoratable");
            ok(!RoomTemplate.decoratable(t,r,new Pos(6,65,t.frontZ()+14)),"corridor not decorative room interior");
            t.designCatalogue=true;Path save=dir.resolve("world.dat");BinaryStore.save(save,u);
            Tower loaded=BinaryStore.load(save).towers.get(t.id);
            ok(loaded.entranceHalfWidth==5&&loaded.designCatalogue&&loaded.rooms.get(r.id).kind==Kind.CINEMA,"new room enum, starter width and catalogue persist");
            try{RoomDesignScan.write(dir,t,area,"invalid\nname",p->new RoomDesignScan.Sample("air",false,false));throw new AssertionError("accepted invalid label");}catch(IllegalArgumentException expected){checks++;}
        }finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
        System.out.println("PASS "+checks+" room design catalogue, scan geometry, variant export, legacy slots and persistence checks");
    }
}
