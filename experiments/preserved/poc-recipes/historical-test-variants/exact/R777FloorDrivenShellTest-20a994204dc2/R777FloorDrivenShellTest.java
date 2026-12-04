import java.util.*;
import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.TowerWorld.*;
import com.simblocktower.core.RoomTemplate.Material;
import com.simblocktower.core.ShellPlacement.*;

/** F1/F2 regression: marker at rear glass uses closest genuine deck, not
 * distance to historical core. No wall silently purchases corridor tiles. */
public final class R777FloorDrivenShellTest {
  static int count;
  static void ok(boolean value,String why){count++;if(!value)throw new AssertionError(why);}
  static class Cells implements WorldView {
    Map<Pos,Material> cells=new HashMap<>();
    public Material read(Pos p){return cells.getOrDefault(p,Material.AIR);}
    public void put(Pos p,Material m){cells.put(p,m);}
    public boolean canPlace(Pos p,Material m){return read(p)==Material.AIR;}
  }
  public static void main(String[] args){
    Tower t=new Universe().create(UUID.randomUUID(),"floor-driven orientation",new Pos(0,64,8),-64,2048);
    int f=1,base=Geometry.floorY(t.core.y(),f),rear=t.frontZ()+15;
    Cells cells=new Cells();
    int markerX=t.core.x()+2;
    // Even on the RIGHT side of the core, the only established floor is
    // to the RIGHT: the new divider must face LEFT and stay at marker X.
    for(int x=markerX+1;x<=markerX+4;x++)for(int dz=14;dz<=15;dz++)
      cells.put(new Pos(x,base,t.frontZ()+dz),Material.FLOOR);
    Pos at=new Pos(markerX,base+1,rear);
    Selection side=ShellPlacement.tabletSide(t,f,at,cells);
    ok(side.face()==Face.LEFT&&side.wallX()==markerX,"nearest floor right of marker sets LEFT, not core orientation");
    var plan=ShellPlacement.wallWithAccessWalkway(t,f,side,cells);
    ok(plan.get(new Pos(markerX,base,rear))==Material.FLOOR,"wall retains its OWN foundation");
    for(int x=t.core.x();x<markerX;x++)
      ok(!plan.containsKey(new Pos(x,base,rear)),"no phantom hallway at "+x);
    cells.cells.clear();
    for(int x=markerX-4;x<markerX;x++)for(int dz=14;dz<=15;dz++)
      cells.put(new Pos(x,base,t.frontZ()+dz),Material.FLOOR);
    side=ShellPlacement.tabletSide(t,f,at,cells);
    ok(side.face()==Face.RIGHT&&side.wallX()==markerX,"nearest left floor sets RIGHT");
    // Existing or projected glazing has no effect on which X partition
    // can be surveyed. The mark on F2 keeps exactly that floor.
    int floor2=2,y2=Geometry.floorY(t.core.y(),floor2)+1;
    Pos proposed=new Pos(markerX,y2,rear);
    var selected=TabletMarkerPlacement.resolve(t,proposed,TabletMarkerPlacement.Tool.CONSTRUCTION,p->true);
    ok(selected.floor()==2&&selected.marker().equals(proposed),"F2 rear-glass survey stays on intended Z/Y");
    ok(ShellPlacement.tabletSide(t,2,selected.marker(),cells).wallX()==markerX,"F2 wall selectable without auto corridor");
    var offered=ConstructionOfferPolicy.available(t,selected.marker(),cells,new ConstructionOfferPolicy.Transport(){
      public boolean landingReady(int floor,int anchor){return false;}
      public boolean connectionAlreadyBuilt(int floor,int anchor,boolean up,boolean escalator){return false;}
      public boolean liftPossible(RoomTemplate.Kind kind,Pos site){return false;}
    });
    ok(!offered.contains(ConstructionOfferPolicy.Offer.WALL),"F2 floating wall denied before lower roof exists");
    // Once every lower-roof tile under that divider has been paid/built,
    // the same F2 marker becomes valid WITHOUT any new F2 floor.
    var upperWall=ShellPlacement.wall(t,2,ShellPlacement.tabletSide(t,2,proposed,cells));
    int base2=Geometry.floorY(t.core.y(),2);
    for(Pos wall:upperWall.keySet())if(wall.y()==base2+1)
      cells.put(new Pos(wall.x(),base2,wall.z()),Material.CEILING);
    offered=ConstructionOfferPolicy.available(t,selected.marker(),cells,new ConstructionOfferPolicy.Transport(){
      public boolean landingReady(int floor,int anchor){return false;}
      public boolean connectionAlreadyBuilt(int floor,int anchor,boolean up,boolean escalator){return false;}
      public boolean liftPossible(RoomTemplate.Kind kind,Pos site){return false;}
    });
    ok(offered.contains(ConstructionOfferPolicy.Offer.WALL),"F2 side wall appears once its entire lower roof exists");
    System.out.println("PASS "+count+" nearest-floor facade/partition/upper-survey checks");
  }
}
