import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.*;
import com.simblocktower.core.RoomTemplate.*;
import com.simblocktower.core.TowerWorld.*;
import java.util.*;

/** Pure regression for paid lift landings on an upper floor with no Shell Block. */
public final class R711UpperLiftWithoutShellTest {
    static int checks;
    static void ok(boolean b,String msg){checks++;if(!b)throw new AssertionError(msg);}
    static class FakeWorld implements WorldView {
        final Map<Pos,Material> blocks=new HashMap<>();
        public Material read(Pos p){return blocks.getOrDefault(p,Material.AIR);}
        public boolean canPlace(Pos p,Material m){return !blocks.containsKey(p);}
        public void put(Pos p,Material m){if(m==Material.AIR)blocks.remove(p);else blocks.put(p,m);}
    }
    public static void main(String[] args){
        Universe u=new Universe();Tower t=u.create(UUID.randomUUID(),"Upper floor",new Pos(0,80,0),-64,1088);
        t.minX=-8;t.maxX=18;
        Kind lift=Kind.ELEVATOR_PHYSICAL;
        int left=6;
        Room ground=new Room(UUID.randomUUID(),lift,left,0);
        ground.status=Status.ACTIVE;ground.everActive=true;t.rooms.put(ground.id,ground);
        // Shell is present only on lobby floor, never on the destination level.
        for(int x=left;x<left+lift.width;x++)t.shellColumns.computeIfAbsent(0,k->new TreeSet<>()).add(x);
        ok(!ShellSystem.registered(t,1,left),"upper floor must start without shell");
        var proposal=PlacementSearch.inspect(u,t,lift,1,left,1);
        ok(proposal.possible()&&proposal.verdict()==PlacementSearch.Verdict.SHELL_REQUIRED,
            "lift must be placeable even when upper shell is missing");
        ok(LiftConstruction.supportedByLift(t,lift,1,left),"operational shaft below must support upper lift");
        ok(!LiftConstruction.supportedByLift(t,lift,2,left),"must not skip an unsupported upper stop");
        ok(PlacementSearch.inspect(u,t,Kind.HOTEL_SINGLE,1,left,1).verdict()==PlacementSearch.Verdict.SHELL_REQUIRED,
            "non-elevator rooms still need paid shell on their own level");
        Room upper=new Room(UUID.randomUUID(),lift,left,1);t.rooms.put(upper.id,upper);
        FakeWorld w=new FakeWorld();
        for(var cell:t.plan(upper).entrySet())if(cell.getValue()!=Material.FREE &&cell.getValue()!=Material.AIR)
            w.put(cell.getKey(),cell.getValue());
        // The upper terminal roof is kept closed until another lift stop is linked.
        int fy=t.core.y()+Geometry.FLOOR_PITCH;
        for(int x=left+1;x<=left+4;x++)for(int z=t.frontZ()+6;z<=t.frontZ()+12;z++)
            w.put(new Pos(x,fy+4,z),Material.CEILING);
        ok(Builder.validate(t,upper,w)==Status.ACTIVE,
            "complete physical lift must validate as operational without upper shell");
        ok(!ShellSystem.registered(t,1,left),"validating elevator must never grant a free shell");
        var next=PlacementSearch.inspect(u,t,lift,2,left,1);
        ok(next.possible()&&next.verdict()==PlacementSearch.Verdict.SHELL_REQUIRED,
            "upper lift should support another lift directly above itself");
        ok(PlacementSearch.inspect(u,t,Kind.HOTEL_SINGLE,2,left,1).verdict()==PlacementSearch.Verdict.NO_SUPPORT,
            "ordinary rooms cannot use elevator-only support loophole");
        Pos landing=new Pos(left+2,fy,t.frontZ()+15);
        ok(w.read(landing)==Material.FLOOR,"destination corridor landing must have a solid floor");
        ok(w.read(landing.plus(0,1,0))==Material.AIR,"landing must have free standing space");
        ok(w.read(landing.plus(0,2,0))==Material.AIR,"landing must have full headroom");
        ok(w.read(new Pos(left+2,fy,t.frontZ()+7))==Material.AIR,
            "vertical shaft must stay open for 4x2 cabin floor");
        System.out.println("PASS "+checks+" R7.11 shell-free upper lift, landing, contiguous support and safety assertions");
    }
}
