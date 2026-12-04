import com.simblocktower.core.*;
import com.simblocktower.core.TowerWorld.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Material;
import java.nio.file.*;
import java.util.*;

/** Pure deterministic regression: cannot erase designed walls or lift slots,
 * cost is distinct from free clearance, journal has checksum and backup.
 */
public final class MaintenanceCoreTest {
    static int checked;
    static void ok(boolean yes,String message){checked++;if(!yes)throw new AssertionError(message);}
    static class World implements WorldView{
        final Map<Pos,Material> cells=new HashMap<>();
        public Material read(Pos p){return cells.getOrDefault(p,Material.AIR);}
        public boolean canPlace(Pos p,Material wanted){return read(p)==Material.AIR;}
        public void put(Pos p,Material m){cells.put(p,m);}
    }
    public static void main(String[] args)throws Exception{
        Universe universe=new Universe();Tower t=universe.create(UUID.randomUUID(),"Maintenance",new Pos(0,80,0),-64,2048);
        t.minX=-8;t.maxX=14;
        int z=t.frontZ();World w=new World();
        for(int x=t.minX;x<=t.maxX;x++){
            t.shellColumns.computeIfAbsent(0,unused->new TreeSet<>()).add(x);
            for(var cell:ShellSystem.column(t,0,x).entrySet())w.put(cell.getKey(),cell.getValue());
        }
        // A real structural panel at the edge must never be cleared as debris.
        Pos wall=new Pos(t.minX,81,z+14);
        t.playerPlacedPositions.add(wall);
        ok(MaintenancePlanner.corridor(t,w,100).isEmpty(),"certified exterior wall stays intact");
        Pos debris=new Pos(3,81,z+14);
        w.put(debris,Material.CORE);t.playerPlacedPositions.add(debris);
        var clearing=MaintenancePlanner.corridor(t,w,100);
        ok(clearing.size()==1&&clearing.getFirst().at().equals(debris),"tracked actual corridor debris cleared");
        ok(clearing.getFirst().coins()==0,"clearance always free");
        // The same physical block in an unregistered column is not ours to erase.
        t.shellColumns.get(0).remove(3);
        ok(MaintenancePlanner.corridor(t,w,100).isEmpty(),"unregistered area protected");
        t.shellColumns.get(0).add(3);
        // Missing shell is an individually priced task; never rebuild shaft holes.
        Pos missing=new Pos(4,80,z+2);w.put(missing,Material.AIR);
        var repairs=MaintenancePlanner.structure(t,w,0,4,1,10);
        ok(repairs.stream().anyMatch(q->q.at().equals(missing)&&q.action()==MaintenancePlanner.Action.REPAIR_SHELL&&q.coins()==1),"shell missing cell queued");
        ok(repairs.stream().noneMatch(q->q.action()==MaintenancePlanner.Action.CLEAR_CORRIDOR),"no clutter injection into structural repair list");
        // Ordered bottom-up; clearance has priority on same floor.
        var queue=new ArrayList<>(repairs);queue.addAll(clearing);queue.sort(MaintenancePlanner.priority());
        ok(queue.getFirst().action()==MaintenancePlanner.Action.CLEAR_CORRIDOR,"clear before paid repair at same elevation");
        // A completed room's corridor-facing six-wide partition is interior
        // only when there is a physical deck BOTH sides of its threshold.
        var room=new Room(UUID.randomUUID(),RoomTemplate.Kind.OFFICE,4,0);
        room.everActive=true;t.rooms.put(room.id,room);
        int doorX=room.leftX+room.kind.width/2;
        int floorY=Geometry.floorY(t.core.y(),0);
        Pos lowerDoor=new Pos(doorX,floorY+1,z+Geometry.ROOM_BACK_Z);
        Pos upperDoor=lowerDoor.plus(0,1,0);
        ok(t.plan(room).get(lowerDoor)==Material.DOOR,"canonical corridor doorway");
        w.put(lowerDoor,Material.WALL);w.put(upperDoor,Material.WALL);
        var passages=MaintenancePlanner.corridor(t,w,100);
        ok(passages.stream().filter(q->q.at().equals(lowerDoor)||q.at().equals(upperDoor)).count()==2,
            "two-block doorway with real deck on both sides is cleared, not rebuilt");
        Pos partition=new Pos(doorX-1,floorY+1,z+Geometry.ROOM_BACK_Z);
        w.put(partition,Material.AIR);
        ok(MaintenancePlanner.structure(t,w,0,doorX-1,1,100).stream().noneMatch(q->q.at().equals(partition)),
            "extra player opening in interior corridor-facing partition remains open");
        Pos interiorDeck=new Pos(doorX,floorY,z+Geometry.ROOM_BACK_Z-1);
        w.put(interiorDeck,Material.AIR);
        ok(MaintenancePlanner.corridor(t,w,100).stream().noneMatch(q->q.at().equals(lowerDoor)),
            "missing room-side floor forbids automatically opening outer boundary");
        w.put(interiorDeck,Material.FLOOR);
        Pos partitionDeck=new Pos(doorX-1,floorY,z+Geometry.ROOM_BACK_Z-1);
        w.put(partitionDeck,Material.AIR);
        ok(MaintenancePlanner.structure(t,w,0,doorX-1,1,100).stream().anyMatch(q->q.at().equals(partition)),
            "without opposite-side floor, missing partition becomes repairable again");
        // An unregistered PLAYER-built full 6x2 corridor-facing wall gets a
        // deterministic center doorway only with real flooring on both sides.
        int panelStart=-6;
        for(int x=panelStart;x<panelStart+6;x++)for(int dy=1;dy<=2;dy++)
            w.put(new Pos(x,floorY+dy,z+Geometry.ROOM_BACK_Z),Material.WALL);
        Pos authored=new Pos(panelStart+1,floorY+1,z+Geometry.ROOM_BACK_Z);
        t.playerPlacedPositions.add(authored);
        Pos panelDoor=new Pos(panelStart+3,floorY+1,z+Geometry.ROOM_BACK_Z);
        ok(MaintenancePlanner.corridor(t,w,100).stream().anyMatch(q->q.at().equals(panelDoor)),
            "physical 6x2 player partition receives one centered corridor opening");
        w.put(panelDoor,Material.AIR);
        ok(MaintenancePlanner.corridor(t,w,100).stream().anyMatch(q->q.at().equals(panelDoor.plus(0,1,0))),
            "second doorway block remains eligible after first is cleared");
        w.put(panelDoor,Material.WALL);
        Pos panelInside=new Pos(panelStart+3,floorY,z+Geometry.ROOM_BACK_Z-1);
        w.put(panelInside,Material.AIR);
        ok(MaintenancePlanner.corridor(t,w,100).stream().noneMatch(q->q.at().equals(panelDoor)),
            "missing room-side deck forbids partition cutting");
        w.put(panelInside,Material.FLOOR);
        Pos extra=new Pos(panelStart+6,floorY+1,z+Geometry.ROOM_BACK_Z);
        w.put(extra,Material.WALL);
        ok(MaintenancePlanner.corridor(t,w,100).stream().noneMatch(q->q.at().equals(panelDoor)),
            "wide player walls do not get progressively riddled with openings");
        Path dir=Files.createTempDirectory("sbt-maintenance-test");Path file=dir.resolve("maintenance.dat");
        var task=repairs.getFirst();var id=UUID.randomUUID();
        var snapshot=new MaintenanceJournal.Snapshot(List.of(new MaintenanceJournal.Crew(t.id,id,128,77,0,4,task,false)));
        MaintenanceJournal.save(file,snapshot);
        ok(MaintenanceJournal.load(file).equals(snapshot),"save/load of funds, unpaid debt, UUID and ongoing physical job");
        MaintenanceJournal.save(file,snapshot);
        byte[] damaged=Files.readAllBytes(file);damaged[damaged.length/2]^=7;Files.write(file,damaged);
        ok(MaintenanceJournal.loadWithBackup(file).equals(snapshot),"corrupt primary recovers good backup");
        try{MaintenanceJournal.load(file);throw new AssertionError("invalid checksum accepted");}catch(java.io.IOException good){checked++;}
        Files.deleteIfExists(file);Files.deleteIfExists(file.resolveSibling("maintenance.dat.bak"));Files.delete(dir);
        System.out.println("PASS "+checked+" maintenance security, account, and backup checks");
    }
}
