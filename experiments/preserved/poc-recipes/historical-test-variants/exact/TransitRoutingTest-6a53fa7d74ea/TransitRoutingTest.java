import java.nio.file.*;
import java.util.*;
import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.*;
import com.simblocktower.core.RoomTemplate.*;
import com.simblocktower.core.TowerWorld.*;

/** End-to-end pure-domain tests for stair holes, elevator alternatives, re-routing and persistence. */
public final class TransitRoutingTest {
    static int checks;
    static void ok(boolean result,String message){checks++;if(!result)throw new AssertionError(message);}
    static final class World implements WorldView {
        final Map<Pos,Material> blocks=new HashMap<>();
        public Material read(Pos p){return blocks.getOrDefault(p,Material.AIR);}
        public boolean canPlace(Pos p,Material m){return read(p)==Material.AIR;}
        public void put(Pos p,Material m){if(m==Material.AIR)blocks.remove(p);else blocks.put(p,m);}
    }
    public static void main(String[] args)throws Exception{
        Universe u=new Universe();Tower t=u.create(UUID.randomUUID(),"Transit Lab",new Pos(0,60,0),-64,1088);
        World world=new World();
        for(int f=0;f<=8;f++)ShellSystem.build(t,f,t.minX,t.maxX,world,0,f==0);
        var start=new TransitSystem.Node(0,0);
        var fourth=new TransitSystem.Node(4,0);
        var fifth=new TransitSystem.Node(5,0);
        ok(!TransitSystem.plan(t,start,fourth).reachable(),"no vertical connection means no route");
        for(int lower=0;lower<5;lower++){
            TransitSystem.Link link=TransitSystem.register(t,TransitSystem.Type.STAIR,0,lower,TransitSystem.Direction.BOTH,true);
            ok(link.lowerFloor()==lower,"stair registered");
        }
        var route4=TransitSystem.plan(t,start,fourth);
        ok(route4.reachable(),"4 flights pass");
        ok(route4.steps().size()==4,"route built before starting trip");
        ok(route4.steps().stream().allMatch(step->step.mode()==TransitSystem.Mode.STAIR),"route only uses stairs");
        ok(!TransitSystem.plan(t,start,fifth).reachable(),"five flights exceed original-style stair limit");
        var link=t.transitLinks.values().iterator().next();
        Pos hole=new Pos(0,t.core.y()+Geometry.FLOOR_PITCH, t.frontZ()+TransitSystem.CORRIDOR_STAIR_Z);
        Pos roof=new Pos(0,t.core.y()+4,t.frontZ()+TransitSystem.CORRIDOR_STAIR_Z);
        ok(TransitSystem.approvedOpening(t,hole,Material.FLOOR,Material.AIR),"corridor floor opening accepted");
        ok(TransitSystem.approvedOpening(t,roof,Material.CEILING,Material.AIR),"lower ceiling opening accepted");
        ok(!TransitSystem.approvedOpening(t,new Pos(-3,hole.y(),hole.z()),Material.FLOOR,Material.AIR),"unregistered opening rejected");
        ok(!TransitSystem.approvedOpening(t,new Pos(0,hole.y(),hole.z()+1),Material.FLOOR,Material.AIR),"opening only in reserved corridor lane");
        world.put(hole,Material.AIR);world.put(roof,Material.AIR);
        ok(ShellSystem.inspect(t,0,world).damagedCells()==0,"approved stair opening does not damage lower floor shell");
        ok(ShellSystem.inspect(t,1,world).damagedCells()==0,"approved stair opening does not damage upper shell");
        var repair=ShellSystem.repair(t,1,world,0);
        ok(repair.placed()==0,"shell repair does not patch stair opening shut");
        Pos cell=new Pos(0,t.core.y()+1,t.frontZ()+TransitSystem.CORRIDOR_STAIR_Z);
        ok(TransitSystem.approvedCorridorCell(t,cell,Material.FREE,Material.STAIR),"correct stair block allowed in corridor");
        ok(!TransitSystem.approvedCorridorCell(t,cell,Material.FREE,Material.ESCALATOR),"wrong transport type rejected");
        var elevator=new ElevatorSystem.Shaft(UUID.randomUUID(),Kind.ELEVATOR_STANDARD,0,8,2);
        elevator.anchorX=0;t.shafts.put(elevator.id,elevator);
        var route5=TransitSystem.plan(t,start,fifth);
        ok(route5.reachable(),"elevator restores path to farther floor");
        ok(route5.steps().stream().anyMatch(step->step.mode()==TransitSystem.Mode.ELEVATOR),"uses elevator after stair budget exhausted");
        TransitSystem.setOperating(t,link.id(),false);
        ok(!TransitSystem.approvedOpening(t,hole,Material.FLOOR,Material.AIR),"broken stairs no longer license hole");
        ok(TransitSystem.plan(t,start,fourth).reachable(),"elevator alternative survives stair outage");
        // A one-way escalator cannot be traversed against its direction.
        var oneWay=TransitSystem.register(t,TransitSystem.Type.ESCALATOR,1,5,TransitSystem.Direction.UP,true);
        ok(oneWay.type()==TransitSystem.Type.ESCALATOR,"escalator registered");
        TransitSystem.setOperating(t,oneWay.id(),false);
        ok(!TransitSystem.approvedCorridorCell(t,new Pos(1,t.core.y()+5*5+1,cell.z()),Material.FREE,Material.ESCALATOR),
            "closed escalator not accepted as a free passable corridor");
        // Re-activate then test pure direction on isolated corridor with no lift attached at x=1.
        TransitSystem.setOperating(t,oneWay.id(),true);
        var climb=TransitSystem.plan(t,new TransitSystem.Node(5,1),new TransitSystem.Node(6,1));
        ok(climb.reachable(),"upward escalator route exists");
        ok(climb.steps().stream().anyMatch(s->s.mode()==TransitSystem.Mode.ESCALATOR),"escalator selected");
        // Persistence is independent from individual Minecraft villagers/entities.
        Path temp=Files.createTempDirectory("sbt-transit").resolve("state.dat");
        BinaryStore.save(temp,u);
        Universe loaded=BinaryStore.load(temp);Tower restored=loaded.towers.get(t.id);
        ok(restored.transitLinks.size()==6,"all transit links restored after restart");
        ok(restored.shafts.values().iterator().next().anchorX==0,"elevator landing coordinate restored");
        ok(!TransitSystem.approvedOpening(restored,hole,Material.FLOOR,Material.AIR),"closed stair remains closed after restart");
        ok(TransitSystem.plan(restored,start,fifth).reachable(),"saved transport graph still navigable");
        Files.deleteIfExists(temp);Files.deleteIfExists(temp.resolveSibling("state.dat.bak"));Files.deleteIfExists(temp.getParent());
        System.out.println("PASS "+checks+" transit route/structural tests.");
    }
}
