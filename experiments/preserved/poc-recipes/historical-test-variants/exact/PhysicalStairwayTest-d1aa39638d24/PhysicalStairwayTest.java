import java.nio.file.*;
import java.util.*;
import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.*;
import com.simblocktower.core.RoomTemplate.*;
import com.simblocktower.core.TowerWorld.*;
import com.simblocktower.core.StairwayBlueprint.*;

/** Real Minecraft-traversable staircase prerequisites: geometry, headroom,
 *  no teleport, retained floor footprint, and safe underground excavation. */
public final class PhysicalStairwayTest {
    static int assertions;
    static void ok(boolean yes,String label){assertions++;if(!yes)throw new AssertionError(label);}
    static Tower newTower(int coreX){
        Tower t=new Universe().create(UUID.randomUUID(),"Stairs",new Pos(coreX,75,0),-64,2048);
        t.minX=coreX-10;t.maxX=coreX+10;return t;
    }
    public static void main(String[] a)throws Exception{
        for(int markerX:new int[]{-3,0,3}){
            Tower t=newTower(0);
            for(int floor:new int[]{-1,0,1}){
                var p=StairwayBlueprint.plan(t,floor,markerX);
                ok(p.steps().size()==5,"Straight flight needs five treads and a landing");
                ok(p.supports().isEmpty(),"Open diagonal flight has no ugly masonry risers");
                ok(p.supports().stream().noneMatch(p.clearance()::contains),
                    "Paid stair support may not occupy the stair headroom clearance");
                ok(p.steps().stream().noneMatch(st->p.supports().contains(st.block().plus(0,-1,0))),
                   "Stair construction never forces a full block below the tread");
                ok(p.lowerFloor()==floor && p.upperFloor()==floor+1,"Floor pair wrong");
                ok(p.lowerLanding().y()==75+floor*5,"Lower landing Y");
                ok(p.upperLanding().y()==75+(floor+1)*5,"Upper landing Y");
                ok(p.steps().get(0).block().y()==p.lowerLanding().y()+1,"First stair tread must start at base+1");
                ok(p.steps().get(4).block().y()==p.upperLanding().y(),"Last stair must meet the upper landing Y");
                for(int i=0;i<p.steps().size();i++){
                    var step=p.steps().get(i);
                    ok(step.block().z()==t.frontZ()+15,"Stair must occupy glass-side Z row");
                    ok(step.block().x()>=t.minX&&step.block().x()<=t.maxX,"Step beyond purchased X");
                    ok(step.block().y()==75+floor*5+i+1,"Each successive stair rises exactly one full block");
                    if(i>0){
                        var old=p.steps().get(i-1).block();
                        ok(Math.abs(old.x()-step.block().x())+Math.abs(old.z()-step.block().z())==1,"No discontinuous stair turns");
                    }
                    ok(p.clearance().contains(step.block().plus(0,1,0)),"Must clear collision above step");
                    ok(p.clearance().contains(step.block().plus(0,2,0)),"Must clear two-block headroom");
                    ok(p.clearance().contains(step.block().plus(0,3,0)),"Roof should be removed early to prevent head collision");
                    ok(step.uphill()==Facing.EAST,"Same upward diagonal on every floor");
                }
                ok(p.clearance().stream().allMatch(pos->pos.z()>=t.frontZ()+14&&pos.z()<=t.frontZ()+15),"Never excavate a room");
                ok(p.clearance().stream().allMatch(pos->pos.x()>=t.minX&&pos.x()<=t.maxX),"Never excavate beyond bought X land");
                ok(!StairwayBlueprint.isStairCell(p,p.lowerLanding()),"Preserve lower landing");
                ok(!StairwayBlueprint.isStairCell(p,p.upperLanding()),"Preserve upper landing");
            }
        }
        Tower t=newTower(0);
        var basement=StairwayBlueprint.plan(t,-1,0);
        var upper=StairwayBlueprint.plan(t,0,0);
        ok(basement.steps().stream().allMatch(e->e.uphill()==Facing.EAST),
            "Basement flight must rise toward +X");
        ok(upper.steps().stream().allMatch(e->e.uphill()==Facing.EAST),
            "Upper flight must rise in SAME direction, no switchback");
        ok(upper.steps().stream().allMatch(e->e.block().z()==t.frontZ()+15),
            "Flight must occupy only the glass-side Z row");
        ok(upper.clearance().stream().anyMatch(e->e.y()==t.core.y()+4&&e.z()==t.frontZ()+15),
            "Roof gap must start earlier than the upper landing");
        ok(basement.steps().stream().noneMatch(s->upper.steps().stream().anyMatch(x->x.block().equals(s.block()))),
            "Building above and below from one tool cannot collide");
        ok(!StairwayBlueprint.isStairCell(basement,new Pos(0,76,t.frontZ()+14)),"Marker must not be overwritten by basement stairs");
        t.minX=-2;t.maxX=2;
        try{StairwayBlueprint.plan(t,0,0);throw new AssertionError("Five X columns cannot contain a safe straight staircase");}
        catch(IllegalArgumentException expected){assertions++;}
        t.maxX=3;
        ok(StairwayBlueprint.plan(t,0,0).steps().size()==5,"Six-column plot fits a straight staircase");
        try{StairwayBlueprint.plan(t,0,4);throw new AssertionError("Outside purchased X allowed");}
        catch(IllegalArgumentException expected){assertions++;}
        // Elevator: two door columns remain open at y+1/2, but y+3 has lintels.
        for(Kind kind:List.of(Kind.ELEVATOR_STANDARD,Kind.ELEVATOR_SERVICE,Kind.ELEVATOR_EXPRESS)){
            var blueprint=RoomTemplate.layout(kind,10,70,0);
            long doors=0;
            for(var e:blueprint.entrySet())if(e.getValue()==Material.ELEVATOR_DOOR && e.getKey().y()==71){
                Pos door=e.getKey();doors++;
                ok(blueprint.get(door.plus(0,1,0))==Material.ELEVATOR_DOOR,"Door upper leaf missing");
                ok(blueprint.get(door.plus(0,2,0))==Material.WALL,"Door lintel missing");
            }
            ok(doors>=1,"No elevator doors in model for "+kind);
        }
        // All dialog column counters must obey the engine's eight-column limit.
        String dialogs="src/main/resources/data/simblocktower/dialog";
        for(Path file:Files.list(Path.of(dialogs)).filter(x->x.toString().endsWith(".json")).toList()){
            String text=Files.readString(file);
            if(text.contains("\"key\": \"columns\""))
                ok(!text.contains("\"end\": 10"),"Land slider >8 in "+file);
        }
        System.out.println("PASS "+assertions+" physical stair, B1, lintel and land-slider assertions");
    }
}
