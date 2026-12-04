import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.*;
import com.simblocktower.core.ShellPlacement.*;
import com.simblocktower.core.TowerWorld.*;
import com.simblocktower.core.RoomTemplate.Material;
import java.util.*;
/** Corner survey has two independent plans; one step into walkway only
 * suggests the side wall, never a facade. */
public final class TabletShellCornerTest {
  static int checks;
  static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
  static class World implements WorldView {
    final Map<Pos,Material> cells=new HashMap<>();
    public Material read(Pos p){return cells.getOrDefault(p,Material.AIR);}
    public void put(Pos p,Material m){cells.put(p,m);}
    public boolean canPlace(Pos p,Material m){return read(p)==Material.AIR;}
  }
  public static void main(String[] args){
    Tower t=new Universe().create(UUID.randomUUID(),"Tablet corner",new Pos(0,64,8),-64,2048);
    World w=new World();int floor=1;int atX=t.maxX-1,fy=Geometry.floorY(t.core.y(),floor)+1;
    Pos corner=new Pos(atX,fy,t.frontZ()+15),inset=corner.plus(0,0,-1);
    Selection side=ShellPlacement.tabletSide(t,floor,corner,w);
    Selection glass=ShellPlacement.tabletFacade(t,floor,corner,w);
    ok(side.face()==Face.RIGHT&&side.wallX()==t.maxX,"right side at rear corner");
    ok(glass.face()==Face.REAR&&glass.leftX()<glass.rightX(),"rear facade at corner");
    ok(ShellPlacement.tabletSide(t,floor,inset,w).face()==Face.RIGHT,"one Z in still side wall");
    ok(ShellPlacement.tabletFacade(t,floor,inset,w).face()==Face.NONE,"one Z in no glass facade");
    ok(ShellPlacement.wallWithAccessWalkway(t,floor,side,w).values().contains(Material.WALL),"side is stone");
    ok(ShellPlacement.wallWithAccessWalkway(t,floor,glass,w).values().contains(Material.GLASS),"rear is glass");
    Selection section=ShellPlacement.section(t,floor,atX,w);
    ok(!ShellPlacement.enclosed(t,floor,section,w),"no floor/ceiling until four walls built");
    // A central marker must NEVER appear to be a side wall just because
    // the nearest exterior boundary happens to be left or right. That old
    // fallback suppressed every stair, lift and escalator in the corridor.
    Pos central=new Pos(t.core.x(),fy,t.frontZ()+Geometry.CORRIDOR_START_Z);
    ok(ShellPlacement.tabletSide(t,floor,central,w).face()==Face.NONE,
        "interior corridor is not misclassified as a side wall");
    w.cells.putAll(ShellPlacement.wall(t,floor,new Selection(Face.LEFT,t.minX,t.minX,t.maxX)));
    w.cells.putAll(ShellPlacement.wall(t,floor,new Selection(Face.RIGHT,t.maxX,t.minX,t.maxX)));
    ok(!ShellPlacement.enclosed(t,floor,section,w),"two side walls alone not enclosed");
    w.cells.putAll(ShellPlacement.wall(t,floor,new Selection(Face.FRONT,0,t.minX,t.maxX)));
    w.cells.putAll(ShellPlacement.wall(t,floor,new Selection(Face.REAR,0,t.minX,t.maxX)));
    ok(ShellPlacement.enclosed(t,floor,section,w),"four walls unlock floor/roof");
    ok(!ShellPlacement.deck(t,floor,section,false).isEmpty(),"enclosed room has physical floor plan");
    ok(!ShellPlacement.deck(t,floor,section,true).isEmpty(),"enclosed room has physical roof plan");
    System.out.println("PASS "+checks+" corner and room enclosure checks");
  }
}
