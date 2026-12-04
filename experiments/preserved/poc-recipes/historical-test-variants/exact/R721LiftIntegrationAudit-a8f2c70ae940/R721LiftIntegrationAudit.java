import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.TowerWorld.*;
import com.simblocktower.core.RoomTemplate.*;
import javax.tools.*;
import com.sun.source.util.JavacTask;
import java.nio.file.*;
import java.util.*;

/** Integrated regression for R7.21. Core checks are executable; Minecraft
 * adapter checks are source + Java syntax checks, NOT NeoForge compilation.
 */
public final class R721LiftIntegrationAudit {
    static long checks;
    static void check(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    static String read(String name)throws Exception{return Files.readString(Path.of(name));}
    public static void main(String[] args)throws Exception{
        Universe u=new Universe();Tower tower=u.create(UUID.randomUUID(),"R721",new Pos(0,80,0),-64,1000);
        tower.minX=-50;tower.maxX=50;
        Room bottom=new Room(UUID.randomUUID(),Kind.ELEVATOR_PHYSICAL,10,0);
        Room top=new Room(UUID.randomUUID(),Kind.ELEVATOR_PHYSICAL,10,2);
        bottom.status=Status.ACTIVE;bottom.everActive=true;
        top.status=Status.ACTIVE;top.everActive=true;
        tower.rooms.put(bottom.id,bottom);tower.rooms.put(top.id,top);
        ElevatorSystem.Shaft shaft=new ElevatorSystem.Shaft(UUID.randomUUID(),Kind.ELEVATOR_PHYSICAL,0,8,0);
        shaft.anchorX=LiftConstruction.anchor(bottom.kind,bottom.leftX);tower.shafts.put(shaft.id,shaft);
        for(int x=bottom.leftX;x<=bottom.rightX();x++){
            check(LiftRoomContext.sameFloor(tower,0,x).orElseThrow()==bottom,
                "a physical marker in an existing X-span belongs to that room");
            check(LiftRoomContext.reference(tower,1,x).isPresent(),
                "a marker on an unbuilt level uses an existing shaft's X columns");
            check(LiftRoomContext.shaft(tower,1,x).orElseThrow()==shaft,
                "an unbuilt level can find the existing shaft instead of inventing another");
            check(LiftRoomContext.overlapsStructure(tower,1,x),
                "even an intermediate unbuilt travel level is reserved by the whole shaft");
        }
        bottom.status=Status.INVALID;
        for(int x=10;x<=15;x++)
            check(LiftRoomContext.sameFloor(tower,0,x).orElseThrow()==bottom,
                "a damaged commissioned room is still owned, not free space");
        check(LiftRoomContext.sameFloor(tower,0,9).isEmpty(),"adjacent free X is not the same room");
        check(LiftRoomContext.reference(tower,1,9).isEmpty(),"no false side attachment");
        check(LiftRoomContext.wallConflicts(tower,0,List.of(new Pos(10,81,tower.frontZ()+8))),
            "a shell wall inside the elevator footprint is forbidden");
        check(!LiftRoomContext.wallConflicts(tower,0,List.of(new Pos(8,81,tower.frontZ()+8))),
            "a shell wall outside the elevator footprint remains legal");
        for(int floor:new int[]{0,2})for(int dy:new int[]{0,4})
            for(int x=11;x<=14;x++)for(int z=1;z<=12;z++)
                check(LiftRoomContext.reservedLiftOpening(tower,new Pos(x,80+5*floor+dy,tower.frontZ()+z)),
                    "shell deck cannot fill cabin's physical travel opening");
        check(!LiftRoomContext.reservedLiftOpening(tower,new Pos(10,80,tower.frontZ()+7)),
            "station's fixed stone side wall is not part of the moving opening");
        check(!LiftRoomContext.reservedLiftOpening(tower,new Pos(11,81,tower.frontZ()+7)),
            "Y1 standing room is not a paid floor/roof slab");
        for(int dy:new int[]{0,4})
            check(LiftRoomContext.reservedLiftOpening(tower,new Pos(11,85+dy,tower.frontZ()+7)),
                "intermediate travel level cannot be filled by a Shell floor or roof");
        check(!LiftRoomContext.reservedLiftOpening(tower,new Pos(11,95,tower.frontZ()+7)),
            "unbuilt third floor outside paid shaft is not silently reserved");
        var selection=new ShellPlacement.Selection(ShellPlacement.Face.FRONT,10,8,17);
        for(int floor:new int[]{0,2}){
            for(boolean roof:new boolean[]{false,true}){
                Map<Pos,Material> cells=ShellPlacement.deck(tower,floor,selection,roof);
                for(int x=11;x<=14;x++)for(int z=1;z<=12;z++)
                    check(!cells.containsKey(new Pos(x,80+5*floor+(roof?4:0),tower.frontZ()+z)),
                        "shell deck must omit entire bought moving shaft, even at terminal");
                check(cells.containsKey(new Pos(10,80+5*floor+(roof?4:0),tower.frontZ()+7)),
                    "floor and ceiling outside the shaft must remain constructible");
            }
        }
        // Disabled by maintenance is NOT a destroyed or unowned structure.
        shaft.disabledStops.add(2);
        check(LiftRoomContext.reference(tower,2,12).orElseThrow()==top,
            "disabled station still belongs to its registered shaft");
        check(LiftRoomContext.overlapsStructure(tower,2,12),
            "disabled stop remains protected from Shell Block walls");
        List<String> compact=LiftDisplayText.hallLines(Map.of('A',0,'B',2,'E',-1),true,false,3);
        check(compact.equals(List.of("Lobby","AL B2","EB1","Queue 3")),
            "hall sign uses two car rows, not an always-visible standby row");
        check(LiftDisplayText.hallLines(Map.of(),false,false,0).get(3).equals("STOP OFF"),
            "disabled station summary uses fourth line, not car row");
        String mod=read("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java");
        String runtime=read("src/main/java/com/simblocktower/minecraft/PhysicalLiftRuntime.java");
        String door=read("src/main/java/com/simblocktower/minecraft/LiftIronDoorActuator.java");
        check(mod.contains("showPhysicalElevatorMenu(player,t,marker)"),
            "real elevator marker uses contextual menu, not static all-buttons dialog");
        for(String option:List.of("Build this floor","Build floor above","Build floor below",
            "Repair floor","Clear debris","Buy elevator · 500 Coins","Open shaft doors",
            "Close shaft doors","Disable floor","Enable floor"))
            check(mod.contains("\""+option+"\""),"conditional elevator UI option: "+option);
        check(!mod.contains("showDialog(player,\"physical_elevator_construction\")"),
            "static menu must not be used for the player physical elevator");
        check(mod.contains("selectedRoomMarker.put(p.getUUID(),snapped)"),
            "marker is bound to selected physical worksite");
        check(mod.contains("detectHandmadeCabin(level,tower,shaft)"),
            "complete hand-built cabin is found during server ticks without a button");
        check(!mod.contains("Commands.literal(\"liftdetect\")"),
            "manual registration is NOT a player command");
        check(mod.contains("LiftRoomContext.wallConflicts(t,ctx.floor(),wanted.keySet())"),
            "shell purchase repeats collision check before payment");
        check(mod.contains("LiftRoomContext.reservedLiftOpening(t,e.getKey())"),
            "shell slab purchase never closes an owned shaft hatch");
        check(mod.contains("runtime!=null&&!runtime.mayOpenMaintenanceDoor(floor)"),
            "disabled door command checks real runtime physical docking safety");
        check(mod.contains("runtime!=null&&runtime.movingSurfaceAt") ||
              mod.contains("pilot!=null&&pilot.movingSurfaceAt"),
            "debris scanner protects exact motor-owned moving cells");
        check(mod.contains("LiftConstruction.recognizedMovingSurface(tower,station,at,actual,view)"),
            "debris scanner also protects complete orphan/handmade cabin shape");
        check(mod.contains("if(!level.hasChunkAt(block)||level.getBlockEntity(block)!=null"),
            "debris mining checks unloaded and block-entity cells before mutation");
        check(mod.contains("ArrayList<BlockPos> cleared=new ArrayList<>()"),
            "debris clear has transactional rollback list");
        check(runtime.contains("LiftIronDoorActuator.apply(level,roomLeft"),
            "moving motor uses shared paired iron door driver");
        check(mod.contains("LiftIronDoorActuator.apply(src.getLevel(),room.leftX"),
            "repair uses same driver as moving motor");
        check(door.contains("ATOMIC_DOOR_FLAGS=2|16") && door.contains("level.setBlock(cell.getKey(),cell.getValue(),ATOMIC_DOOR_FLAGS)"),
            "paired doors use deferred neighbor-update write and local rollback states");
        // The entire Java source parses, catching syntax errors from edits;
        // Java type checking against Minecraft requires the Windows build.
        JavaCompiler compiler=ToolProvider.getSystemJavaCompiler();
        check(compiler!=null,"JDK compiler required");
        DiagnosticCollector<JavaFileObject> diags=new DiagnosticCollector<>();
        try(StandardJavaFileManager fm=compiler.getStandardFileManager(diags,null,null)){
            var units=fm.getJavaFileObjectsFromStrings(List.of(
                "src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java",
                "src/main/java/com/simblocktower/minecraft/PhysicalLiftRuntime.java",
                "src/main/java/com/simblocktower/minecraft/LiftIronDoorActuator.java"));
            JavacTask task=(JavacTask)compiler.getTask(null,fm,diags,List.of("-proc:none"),null,units);
            for(var unused:task.parse())checks++;
        }
        check(diags.getDiagnostics().stream().noneMatch(d->d.getKind()==Diagnostic.Kind.ERROR),
            "adapter Java syntax parser found errors: "+diags.getDiagnostics());
        System.out.println("PASS "+checks+" R7.21 marker ownership, shell collision, cabin protection, conditional UX and parser assertions");
    }
}
