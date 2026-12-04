import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Kind;
import com.simblocktower.core.TowerWorld.*;
import java.util.*;

/** The same read-only selection can be used by both tablets and a future
 * administrative inspector. No Minecraft dependencies, payment or mutation. */
public final class ExistingStructureSelectionTest {
    private static int checks;
    private static void ok(boolean yes,String why){checks++;if(!yes)throw new AssertionError(why);}
    public static void main(String[] args){
        Tower t=new Universe().create(UUID.randomUUID(),"Selector",new Pos(0,64,8),-64,2048);
        int z=t.frontZ(),base=t.core.y(),one=Geometry.floorY(base,1);
        var office=new Room(UUID.randomUUID(),Kind.OFFICE,-4,0);
        t.rooms.put(office.id,office);
        ok(ExistingStructureSelection.room(t,new Pos(0,base+1,z+13))==null,
            "unfinished rooms must never look commissioned");
        office.everActive=true;office.status=Status.ACTIVE;
        ok(ExistingStructureSelection.room(t,new Pos(0,base+1,z+13))==office,
            "active room selected within exact registered floor and X span");
        ok(ExistingStructureSelection.room(t,new Pos(8,base+1,z+13))==null,
            "room outside purchased land cannot be selected");
        ok(ExistingStructureSelection.room(t,new Pos(0,one+1,z+13))==null,
            "same X on different storey is not the old room");
        ok(ExistingStructureSelection.room(t,new Pos(0,base+1,z+16))==null,
            "front/rear facade is not automatically a room");
        var link=new TransitSystem.Link(UUID.randomUUID(),TransitSystem.Type.STAIR,0,0,
            TransitSystem.Direction.BOTH,true);
        t.transitLinks.put(link.id(),link);
        ok(ExistingStructureSelection.stair(t,new Pos(0,base+1,z+15))==link,
            "registered operating staircase selected on lower floor");
        ok(ExistingStructureSelection.stair(t,new Pos(0,one+1,z+15))==link,
            "registered operating staircase selected on upper floor");
        ok(ExistingStructureSelection.transport(t,new Pos(0,one+1,z+14)),
            "stair is an existing transport at upper landing");
        ok(ExistingStructureSelection.stair(t,new Pos(0,base+1,z+10))==null,
            "stair cannot select from ordinary room interior");
        t.transitLinks.put(link.id(),new TransitSystem.Link(link.id(),link.type(),link.x(),
            link.lowerFloor(),link.direction(),false));
        ok(ExistingStructureSelection.stair(t,new Pos(0,base+1,z+15))==null,
            "closed connection cannot be selected for extension");
        ok(!ExistingStructureSelection.transport(t,new Pos(0,one+1,z+14)),
            "closed connection is not operational transport");
        var lift=new Room(UUID.randomUUID(),Kind.ELEVATOR_SERVICE,0,1);
        lift.status=Status.ACTIVE;lift.everActive=true;t.rooms.put(lift.id,lift);
        ok(ExistingStructureSelection.lift(t,new Pos(1,one+1,z+14))==lift,
            "built service lift selected by exact room identity");
        ok(ExistingStructureSelection.lift(t,new Pos(4,one+1,z+14))==null,
            "neighboring empty bay does not select a different shaft");
        ok(ExistingStructureSelection.lift(t,new Pos(1,base+1,z+14))==null,
            "lift selected on wrong storey cannot operate that station");
        ok(ExistingStructureSelection.lift(t,new Pos(1,one+1,z+10))==null,
            "survey in room interior does not select an elevator menu");
        ok(office.status==Status.ACTIVE&&lift.status==Status.ACTIVE,
            "selection is read-only, no room lifecycle mutation");
        System.out.println("PASS "+checks+" existing room/stair/lift selection invariants");
    }
}
