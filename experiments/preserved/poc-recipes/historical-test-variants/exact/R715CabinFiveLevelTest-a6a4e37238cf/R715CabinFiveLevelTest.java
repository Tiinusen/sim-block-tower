import com.simblocktower.core.*;
import com.simblocktower.core.TowerWorld.*;
import com.simblocktower.core.RoomTemplate.*;
import com.simblocktower.core.Geometry.Pos;
import java.util.*;
import java.nio.file.*;

/** R7.15 geometry contract: fixed 5-level shaft + moving Y0/Y4 surfaces.
 * The source checks are guards only, not NeoForge API compilation.
 */
public final class R715CabinFiveLevelTest {
    static int checks;
    static void check(boolean value,String reason){checks++;if(!value)throw new AssertionError(reason);}
    static final class Fake implements WorldView {
        Map<Pos,Material> blocks=new HashMap<>();
        public Material read(Pos p){return blocks.getOrDefault(p,Material.AIR);}
        public void put(Pos p,Material m){if(m==Material.AIR)blocks.remove(p);else blocks.put(p,m);}
        public boolean canPlace(Pos p,Material m){return read(p)==Material.AIR;}
    }
    public static void main(String[] args)throws Exception {
        check(Geometry.FLOOR_PITCH==5,"world floor height must remain 5");
        check(GridLiftCabin.TRAVEL_Z==1&&GridLiftCabin.DOCK_OFFSET==10,
            "rear two lanes begin immediately behind the fixed glass at Z0");
        check(LiftShaftGeometry.CABIN_HEIGHT==5,"Y0..Y4 cabin height");
        check(GridLiftCabin.ROOF_DY==Geometry.FLOOR_PITCH-1,"roof Y4, NOT Y3");
        check(BlockStepLift.ROOF_OFFSET==GridLiftCabin.ROOF_DY,"both step controllers share Y4 roof");
        var fixed=LiftShaftGeometry.envelope();
        check(fixed.movingFloor().size()==8&&fixed.movingRoof().size()==8,"4x2 deck and roof");
        check(fixed.movingFloor().stream().allMatch(p->p.y()==0),"deck is Y0");
        check(fixed.movingRoof().stream().allMatch(p->p.y()==4),"roof is Y4");
        check(fixed.rearGlass().stream().map(p->p.y()).collect(java.util.stream.Collectors.toSet()).equals(Set.of(1,2,3)),
            "fixed glass spans all three free levels");
        check(fixed.leftStone().stream().map(p->p.y()).collect(java.util.stream.Collectors.toSet()).equals(Set.of(1,2,3)),
            "fixed stone spans all three free levels");
        var blueprint=RoomTemplate.layout(Kind.ELEVATOR_PHYSICAL,100,80,1);
        for(int x=101;x<=104;x++)for(int z=GridLiftCabin.TRAVEL_Z;z<=GridLiftCabin.TRAVEL_Z+GridLiftCabin.DOCK_OFFSET+1;z++){
            check(blueprint.get(new Pos(x,85,z))==Material.FREE,"the shaft floor is not fixed");
            check(blueprint.get(new Pos(x,89,z))==Material.FREE,"the shaft roof is not fixed");
            for(int dy=1;dy<=3;dy++)check(blueprint.get(new Pos(x,85+dy,z))==Material.FREE,
                "three free standing Y cells, not two");
        }
        Universe world=new Universe();
        Tower tower=world.create(UUID.randomUUID(),"R715 profile",new Pos(0,80,0),-64,1000);
        tower.minX=-30;tower.maxX=30;
        Room room=new Room(UUID.randomUUID(),Kind.ELEVATOR_PHYSICAL,10,0);
        Fake blocks=new Fake();
        Pos floor=new Pos(room.leftX+1,80,tower.frontZ()+GridLiftCabin.TRAVEL_Z);
        Pos roof=new Pos(room.leftX+1,84,tower.frontZ()+GridLiftCabin.TRAVEL_Z);
        for(int dx=1;dx<=4;dx++)for(int dz=0;dz<2;dz++){
            int x=room.leftX+dx,z=tower.frontZ()+GridLiftCabin.TRAVEL_Z+dz;
            blocks.put(new Pos(x,80,z),Material.FLOOR);
            blocks.put(new Pos(x,84,z),Material.CEILING);
        }
        check(LiftConstruction.recognizedMovingSurface(tower,room,floor,Material.FLOOR,blocks),
            "deck accompanied by COMPLETE Y4 roof is a moving cabin");
        check(LiftConstruction.recognizedMovingSurface(tower,room,roof,Material.CEILING,blocks),
            "roof at Y4 is a moving cabin, not a broken ceiling");
        for(int dx=1;dx<=4;dx++)for(int dz=0;dz<2;dz++){
            int x=room.leftX+dx,z=tower.frontZ()+GridLiftCabin.TRAVEL_Z+dz;
            blocks.put(new Pos(x,84,z),Material.AIR);
            blocks.put(new Pos(x,83,z),Material.CEILING);
        }
        check(!LiftConstruction.recognizedMovingSurface(tower,room,floor,Material.FLOOR,blocks),
            "obsolete Y3 roof must not pass validation as current 5-level cabin");
        String mod=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java"));
        check(mod.contains("deck.above(GridLiftCabin.ROOF_DY)"),
            "manual 4x2 cabin registration must require the Y4 roof");
        check(mod.contains("LAST_LAND_COLUMNS.put(p.getUUID(),columns)"),
            "last successful land amount recorded per player");
        check(mod.contains("id=id+\"_pref\"+previous"),
            "per-player land dialog preference selected at open");
        String runtime=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/PhysicalLiftRuntime.java"));
        check(runtime.contains("migrateOldThreeHighCabin()"),"safely migrate a parked old cabin");
        check(runtime.contains("dy<GridLiftCabin.ROOF_DY"),"collision must check Y1,Y2,Y3");
        check(runtime.contains("pose.y()+GridLiftCabin.ROOF_DY"),"occupant volume includes full body height");
        check(runtime.contains("+GridLiftCabin.ROOF_DY;"),"shaft scanner sees the top Y4 layer");
        check(runtime.contains("y==floorY+GridLiftCabin.ROOF_DY")
                &&runtime.contains("state.is(Blocks.QUARTZ_BLOCK)"),
            "verified top terminal roof is removable when first cabin is purchased");
        check(runtime.contains("z0+GridLiftCabin.DOCK_OFFSET+1"),
            "preflight covers ALL Z rows from the glass to the door");
        String path="src/main/resources/data/simblocktower/dialog/";
        for(String name:List.of("shell_marker_actions.json","shell_r73_side_edge_done.json",
            "shell_r73_side_edge_build.json","land_actions.json"))
            check(Files.readString(Path.of(path+name)).contains("\"initial\": 8"),
                "buy-land first-selection default 8 in "+name);
        for(String name:List.of("shell_marker_actions","shell_r73_side_edge_done",
            "shell_r73_side_edge_build","land_actions"))
            for(int n=1;n<8;n++)check(Files.readString(Path.of(path+name+"_pref"+n+".json"))
                .contains("\"initial\": "+n),"land preference dialog must exist for "+name+" @ "+n);
        System.out.println("PASS "+checks+" five-level cabin and protected runtime geometry assertions");
    }
}
