import java.util.*;
import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.*;
import com.simblocktower.core.RoomTemplate.*;
import com.simblocktower.core.TowerWorld.*;

/** Every lift opening belongs to a real shared two-floor connection.
 *  Unused shaft ends retain safe caps until connected. No invented upper floor.
 */
public class LiftShaftBoundaryTest {
    static int assertions;
    static void check(boolean value,String name){ assertions++;if(!value)throw new AssertionError(name); }
    static final class Fake implements WorldView {
        final Map<Pos,Material> blocks=new HashMap<>();
        @Override public Material read(Pos p){return blocks.getOrDefault(p,Material.AIR);}
        @Override public void put(Pos p,Material m){if(m==Material.AIR)blocks.remove(p);else blocks.put(p,m);}
        @Override public boolean canPlace(Pos p,Material m){return read(p)==Material.AIR;}
    }
    static void installShell(Tower t,Fake f,int floor,int from,int end){
        for(int x=from;x<=end;x++){
            ShellSystem.column(t,floor,x).forEach(f::put);
            t.shellColumns.computeIfAbsent(floor,k->new TreeSet<>()).add(x);
        }
    }
    static void installRoom(Tower t,Fake f,Room r){
        t.rooms.put(r.id,r);
        for(var cell:t.plan(r).entrySet()){
            Material m=cell.getValue();Pos at=cell.getKey();
            if(m==Material.FREE){
                f.put(at,Material.AIR);
            }else if(m!=Material.ELEVATOR_CAR&&m!=Material.AIR)f.put(at,m);
        }
    }
    public static void main(String[] args){
        Universe world=new Universe();Tower tower=world.create(UUID.randomUUID(),"Lift Shell",new Pos(0,80,0),-64,1088);
        tower.minX=-20;tower.maxX=20;
        int left=8,right=left+Kind.ELEVATOR_STANDARD.width-1;
        Fake blocks=new Fake();
        installShell(tower,blocks,0,left,right);
        installShell(tower,blocks,1,left,right);
        Room ground=new Room(UUID.randomUUID(),Kind.ELEVATOR_STANDARD,left,0);
        installRoom(tower,blocks,ground);
        check(Builder.validate(tower,ground,blocks)==Status.ACTIVE,"standalone lift should have complete open shaft");
        var hatch0=tower.plan(ground).entrySet().stream()
            .filter(e->LiftConstruction.hatch(tower,ground,e.getKey())).toList();
        check(hatch0.size()==48,"two X by twelve Z at each end");
        for(var c:hatch0){
            int y=ground.floor*Geometry.FLOOR_PITCH+tower.core.y();
            Material cap=c.getKey().y()==y?Material.FLOOR:Material.CEILING;
            check(blocks.read(c.getKey())==Material.AIR,"terminal hatch must be clear");
            check(!LiftConstruction.connectedHatch(tower,c.getKey()),"standalone shaft should not have connected openings");
        }
        // Buying roof while an elevator stops here but does not go higher
        // remains possible – Shell Block must see the cap as a roof component.
        var box=new ShellPlacement.Selection(ShellPlacement.Face.FRONT,left,left,right);
        check(ShellPlacement.deck(tower,0,box,true).keySet().stream().noneMatch(
            at->LiftConstruction.hatch(tower,ground,at)),"terminal roof must not close shaft");
        Room upper=new Room(UUID.randomUUID(),Kind.ELEVATOR_STANDARD,left,1);
        installRoom(tower,blocks,upper);
        ground.status=Status.PARTIAL;upper.status=Status.PARTIAL;
        int seamCount=0;
        for(var room:List.of(ground,upper))for(var e:tower.plan(room).entrySet()){
            Pos at=e.getKey();boolean upperEnd=at.y()==tower.core.y()+room.floor*Geometry.FLOOR_PITCH+4;
            if(LiftConstruction.hatch(tower,room,at)&&((room==ground&&upperEnd)||(room==upper&&!upperEnd))){
                blocks.put(at,Material.AIR);seamCount++;
                check(LiftConstruction.connectedHatch(tower,at),"new shaft seam not recognized");
            }
        }
        check(seamCount==48,"an actual connection opens two 2x2 slabs only");
        check(Builder.validate(tower,ground,blocks)==Status.ACTIVE,"lower room cannot operate with open seam");
        check(Builder.validate(tower,upper,blocks)==Status.ACTIVE,"upper room cannot operate with open seam");
        check(ShellSystem.inspect(tower,0,blocks).damagedCells()==0,"shared roof must accept only connected holes");
        check(ShellSystem.inspect(tower,1,blocks).damagedCells()==0,"shared upper deck must accept only connected holes");
        check(ShellPlacement.deck(tower,0,box,true).keySet().stream().noneMatch(
            at->LiftConstruction.connectedHatch(tower,at)),"Shell Block should not close linked shaft");
        Pos sample=tower.plan(ground).keySet().stream().filter(at->LiftConstruction.hatch(tower,ground,at)
            &&at.y()==tower.core.y()+4).findFirst().orElseThrow();
        blocks.put(sample,Material.CEILING);
        check(Builder.validate(tower,ground,blocks)==Status.INVALID,"closing occupied upper shaft must invalidate elevator");
        blocks.put(sample,Material.AIR);
        check(Builder.validate(tower,ground,blocks)==Status.ACTIVE,"reopened connected shaft should recover");
        // No second level beyond upper: top cap is preserved, not a free floor.
        for(var e:tower.plan(upper).entrySet())if(LiftConstruction.hatch(tower,upper,e.getKey())
            &&e.getKey().y()==tower.core.y()+Geometry.FLOOR_PITCH+4)
            check(blocks.read(e.getKey())==Material.AIR,"top terminal roof was silently removed");
        System.out.println("PASS "+assertions+" R7.29 open terminals / twelve-Z shaft openings / shell coexistence checks");
    }
}
