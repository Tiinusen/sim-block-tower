import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Material;
import com.simblocktower.core.TowerWorld.*;
import java.util.*;

/** A wall quote MUST NOT invent a paid corridor to the Tower Core;
 * interior passage still requires actual floor on both sides. */
public final class ShellWalkwayPlanTest {
  static int checks;
  static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
  public static void main(String[] args){
    Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Walkway",new Pos(0,64,8),100000,40);
    t.centeredCore=true;
    int floor=1,y=Geometry.floorY(t.core.y(),floor),z=t.frontZ();
    HashMap<Pos,Material> world=new HashMap<>();
    WorldView view=new WorldView(){
      public Material read(Pos p){return world.getOrDefault(p,Material.AIR);}
      public boolean canPlace(Pos p,Material m){return read(p)==Material.AIR;}
      public void put(Pos p,Material m){world.put(p,m);}
    };
    var wall=new ShellPlacement.Selection(ShellPlacement.Face.RIGHT,4,t.minX,4);
    var paid=ShellPlacement.wallWithAccessWalkway(t,floor,wall,view);
    for(int x=0;x<4;x++)for(int dz=14;dz<=15;dz++)
      ok(!paid.containsKey(new Pos(x,y,z+dz)),"no automatic corridor bridge to wall");
    for(int dz=14;dz<=15;dz++)
      ok(paid.get(new Pos(4,y,z+dz))==Material.FLOOR,"paid only wall's own footing");
    ok(!paid.containsKey(new Pos(0,y,z+10)),"no invented room interior deck");
    var lobby=ShellPlacement.wallWithAccessWalkway(t,0,wall,view);
    ok(!lobby.containsKey(new Pos(2,t.core.y(),z+14)),"no new lobby floor bridge");
    for(int dz=14;dz<=15;dz++){
      world.put(new Pos(3,y,z+dz),Material.FLOOR);
      world.put(new Pos(5,y,z+dz),Material.FLOOR);
    }
    paid=ShellPlacement.wallWithAccessWalkway(t,floor,wall,view);
    for(int dy=1;dy<=2;dy++)for(int dz=14;dz<=15;dz++)
      ok(!paid.containsKey(new Pos(4,y+dy,z+dz)),"two-high shared corridor opening");
    ok(paid.get(new Pos(4,y+3,z+14))==Material.WALL,"lintel remains solid");
    for(var e:paid.entrySet())world.put(e.getKey(),e.getValue());
    ok(ShellPlacement.sideComplete(t,floor,4,view),"intentionally open interior wall considered complete");
    world.remove(new Pos(3,y,z+15));
    ok(!ShellPlacement.sideComplete(t,floor,4,view),"door not auto-authorized without both floor rows");
    world.put(new Pos(3,y,z+15),Material.FLOOR);
    t.shellColumns.computeIfAbsent(floor,ignored->new TreeSet<>()).add(4);
    // The old outside wall is now a registered interior divider.  Repair
    // should remove exactly two walking columns x two high, not the lintel.
    for(int dy=1;dy<=3;dy++)for(int dz=1;dz<=15;dz++)
      world.put(new Pos(4,y+dy,z+dz),Material.WALL);
    var clearance=MaintenancePlanner.corridor(t,view,100);
    for(int dy=1;dy<=2;dy++)for(int dz=14;dz<=15;dz++){
      Pos at=new Pos(4,y+dy,z+dz);
      ok(clearance.stream().anyMatch(c->c.at().equals(at)&&c.action()==MaintenancePlanner.Action.CLEAR_CORRIDOR
        &&c.coins()==0),"formerly exterior wall opened at "+at);
    }
    ok(clearance.stream().noneMatch(c->c.at().equals(new Pos(4,y+3,z+14))),"lintel always preserved");
    world.remove(new Pos(4,y+1,z+14));
    clearance=MaintenancePlanner.corridor(t,view,100);
    ok(clearance.stream().anyMatch(c->c.at().equals(new Pos(4,y+2,z+14))),"second half remains a task");
    world.remove(new Pos(3,y,z+15));
    clearance=MaintenancePlanner.corridor(t,view,100);
    ok(clearance.stream().noneMatch(c->c.at().x()==4),"opening forbidden without full two-sided floor");
    System.out.println("PASS "+checks+" independent wall footing / interior passage tests");
  }
}
