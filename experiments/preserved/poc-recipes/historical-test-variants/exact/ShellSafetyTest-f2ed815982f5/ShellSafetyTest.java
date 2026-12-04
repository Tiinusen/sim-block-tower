import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.*;
import com.simblocktower.core.RoomTemplate.*;
import com.simblocktower.core.TowerWorld.*;
import java.util.*;
import java.nio.file.*;

/** Structural protections, room validity, facade edits, save-migration basics. */
public class ShellSafetyTest {
    private static int checks;
    static void check(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}
    static class World implements WorldView {
        final Map<Pos,Material> blocks=new HashMap<>();
        Tower tower;
        World(Tower t){tower=t;}
        public Material read(Pos p){return blocks.getOrDefault(p,Material.AIR);}
        public boolean canPlace(Pos p,Material m){return read(p)==Material.AIR;}
        public void put(Pos p,Material m){if(m==Material.AIR)blocks.remove(p);else blocks.put(p,m);}
        public boolean canReplaceShell(Pos p,Material from,Material to){
            if(from!=Material.GLASS||(to!=Material.WALL&&to!=Material.ELEVATOR_GLASS))return false;
            int floor=Geometry.floorAt(tower.core.y(),p.y());
            return ShellSystem.registered(tower,floor,p.x())&&ShellSystem.column(tower,floor,p.x()).get(p)==Material.GLASS;
        }
    }
    public static void main(String[] a)throws Exception{
        Universe universe=new Universe();Tower t=universe.create(UUID.randomUUID(),"Shell Lab",new Pos(0,80,0),-64,1088);
        World w=new World(t);
        // Keep the legacy five-column fixture for the exact paid extension checks.
        t.minX=-2;t.maxX=2;t.framedEntrance=false;t.entranceHalfWidth=2;
        var registered=ShellSystem.build(t,0,t.minX,t.maxX,w,0,true);
        check(registered.columns()==5&&registered.coins()==0,"five-column starter shell in test fixture");
        // R5 land starts at five columns, rather than granting an entire free facade.
        check(t.expandTo(3,11,12,0),"pay for office footprint beyond starter entrance");
        Room office=t.blueprint(Kind.OFFICE,0,3,true);
        check(!Builder.construct(t,office,w,false,true,0),"no construction before supporting shell");
        var officeDeck=ShellSystem.build(t,0,3,11,w,0,false);
        check(officeDeck.columns()==9&&officeDeck.coins()>0,"office shell must be purchased");
        check(ShellSystem.inspect(t,0,w).damagedCells()==0,"intact fresh shell");
        check(Builder.construct(t,office,w,false,true,0),"office can complete on common shell");
        check(office.status==Status.ACTIVE&&office.everActive,"room commissioned");
        var roof=new Pos(office.leftX+1,84,3);
        check(w.read(roof)==Material.CEILING,"shared ceiling exists");
        int totalBefore=w.blocks.size();
        w.put(roof,Material.AIR);
        check(Builder.validate(t,office,w)==Status.INVALID,"missing ceiling invalidates commissioned room");
        check(t.rooms.containsKey(office.id),"damaged room registration retained");
        check(ShellSystem.registered(t,0,roof.x()),"structural shell registration retained");
        check(w.blocks.size()==totalBefore-1,"exactly one block removed, no cascade demolition");
        check(ShellSystem.inspect(t,0,w).damagedCells()==1,"missing roof detected once");
        var repair=ShellSystem.repair(t,0,w,0);
        check(repair.placed()==1&&repair.coins()==1,"repair only missing roof");
        check(Builder.validate(t,office,w)==Status.ACTIVE,"room automatically restored after repair");
        // Manually damaged wall belongs to the room, not the shell: repair roof does not reconstruct it.
        var wall=t.plan(office).entrySet().stream().filter(e->e.getValue()==Material.WALL).findFirst().orElseThrow().getKey();
        w.put(wall,Material.AIR);
        check(Builder.validate(t,office,w)==Status.INVALID,"wall damage invalidates room");
        var emptyRepair=ShellSystem.repair(t,0,w,0);
        check(emptyRepair.placed()==0,"shell repair does not secretly rebuild room partitions");
        check(w.read(wall)==Material.AIR,"missing room wall preserved for manual repair");
        w.put(wall,Material.WALL);
        check(Builder.validate(t,office,w)==Status.ACTIVE,"manual wall repair reactivates room");
        // Elevator blueprints intentionally replace outer facade glass with elevator glass/walls.
        check(t.expandTo(-12,11,12,0),"pay for separate elevator footprint");
        var elevatorDeck=ShellSystem.build(t,0,-12,-9,w,0,false);
        check(elevatorDeck.columns()==4,"elevator shell must be built");
        Room elevator=t.blueprint(Kind.ELEVATOR_STANDARD,0,-12,true);
        check(Builder.construct(t,elevator,w,false,true,0),"standard elevator can replace owned front facade safely");
        check(elevator.status==Status.ACTIVE,"elevator construction is active");
        check(ShellSystem.inspect(t,0,w).damagedCells()==0,"elevator facade overrides are valid shell surfaces");
        Pos changedFacade=new Pos(elevator.leftX+1,t.core.y()+1,t.core.z());
        check(w.read(changedFacade)==Material.AIR,"physical cabin aisle must be open at z8");
        Pos outerFacade=new Pos(elevator.leftX+1,t.core.y()+1,t.frontZ());
        check(w.read(outerFacade)==Material.GLASS,"actual outer facade glass still built");
        check(t.rooms.containsKey(elevator.id),"registered elevator not erased by shell ownership");
        // Manual player-placed shell cells qualify for protection before certification.
        Tower handmade=universe.create(UUID.randomUUID(),"Craft Tower",new Pos(80,80,40),-64,1088);
        World hand=new World(handmade);
        Pos partialCell=ShellSystem.column(handmade,0,handmade.minX).entrySet().stream()
                .filter(e->e.getValue()==Material.CEILING).findFirst().orElseThrow().getKey();
        hand.put(partialCell,Material.CEILING);
        check(ShellSystem.correctCell(handmade,partialCell,hand.read(partialCell)),"partial manual shell is a legitimate protected block");
        check(ShellSystem.builtColumns(handmade,0)==0,"partial column is NOT falsely registered as a valid shell");
        try{ShellSystem.certify(handmade,0,handmade.minX,handmade.minX,hand);throw new AssertionError("partial certified");}
        catch(IllegalStateException expected){checks++;}
        check(hand.read(partialCell)==Material.CEILING,"failed certification did not destroy manually placed ceiling");
        for(var e:ShellSystem.column(handmade,0,handmade.minX).entrySet())hand.put(e.getKey(),e.getValue());
        check(ShellSystem.certify(handmade,0,handmade.minX,handmade.minX,hand).columns()==1,"completed manual column certified for free");
        check(handmade.shellColumns.get(0).size()==1,"manual shell persists as separate registered structure");
        // Save/load retains shell and room commissioning state.
        Path file=Files.createTempDirectory("shell-safety").resolve("world.dat");
        BinaryStore.save(file,universe);Universe reloaded=BinaryStore.load(file);
        check(reloaded.towers.size()==2,"two-tower shell snapshot");
        Tower restored=reloaded.towers.get(t.id);
        check(ShellSystem.builtColumns(restored,0)==18,"shell remains after restart");
        check(restored.rooms.get(office.id).everActive,"room life history remains after restart");
        check(restored.money.balance()==t.money.balance(),"shell repair debit persists");
        // Expansion does not silently build the envelope.
        int gapsBefore=ShellSystem.inspect(t,0,w).unbuiltColumns();
        var quote=LandPolicy.quote(t,LandPolicy.Side.RIGHT,3);LandPolicy.applyPaidClaim(t,quote);
        check(ShellSystem.inspect(t,0,w).unbuiltColumns()==gapsBefore+3,"claimed, unbuilt floor adds 3 new columns");
        check(!ShellSystem.registered(t,0,12)&&!ShellSystem.registered(t,0,14),"new columns initially unregistered");
        long balanceBefore=t.money.balance();
        var ext=ShellSystem.buildPurchasedLobby(t,12,14,w,1);
        check(ext.coins()==0&&t.money.balance()==balanceBefore,"land price covers extension; no duplicate shell charge");
        check(ShellSystem.inspect(t,0,w).unbuiltColumns()==gapsBefore,"new extension registered without completing old gaps");
        // Clear preflight prevents block loss, even if a structural location is obstructed.
        t.shellColumns.get(0).remove(14);Pos blocked=new Pos(14,84,2);
        w.put(blocked,Material.FURNITURE);int before=w.blocks.size();
        try{ShellSystem.build(t,0,14,14,w,1,false);throw new AssertionError("obstruction accepted");}
        catch(IllegalStateException expected){checks++;}
        check(w.read(blocked)==Material.FURNITURE&&w.blocks.size()==before,"failed shell transaction changed nothing");
        // An upper floor may rely on the shell below even if the office is damaged.
        var floor1=ShellSystem.build(t,1,office.leftX,office.rightX(),w,1,false);
        check(floor1.columns()==9,"upper floor has structural support independent of room status");
        check(t.shellColumns.get(1).size()==9,"upper deck tracked");
        Files.deleteIfExists(file);Files.deleteIfExists(file.resolveSibling("world.dat.bak"));Files.deleteIfExists(file.getParent());
        System.out.println("PASS "+checks+" shell-safety assertions.");
    }
}
