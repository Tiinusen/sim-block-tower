import com.simblocktower.core.*;
import com.simblocktower.core.TowerWorld.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Material;
import java.util.*;
public final class R778UpperRoofSupportTest{
  static int n;
  static void ok(boolean x,String m){n++;if(!x)throw new AssertionError(m);}
  static void run(){
    Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Roof support",new Pos(0,64,8),5000,60);
    int floor=1,base=Geometry.floorY(t.core.y(),floor);
    var sel=new ShellPlacement.Selection(ShellPlacement.Face.LEFT,t.minX,t.minX,t.maxX);
    Map<Pos,Material> live=new HashMap<>();
    WorldView view=new WorldView(){
      public Material read(Pos p){return live.getOrDefault(p,Material.AIR);}
      public void put(Pos p,Material m){live.put(p,m);}
      public boolean canPlace(Pos p,Material m){return true;}
    };
    ok(!ShellPlacement.supportedByLowerRoof(t,floor,sel,view),"no F0 roof forbids floating F1 wall");
    Map<Pos,Material> paid=ShellPlacement.wall(t,floor,sel);
    for(Pos p:paid.keySet())if(p.y()==base+1)live.put(new Pos(p.x(),base,p.z()),Material.CEILING);
    ok(ShellPlacement.supportedByLowerRoof(t,floor,sel,view),"entire previous roof supports upper wall, no F1 floor needed");
    var plan=ShellPlacement.wallWithAccessWalkway(t,floor,sel,view);
    ok(plan.keySet().stream().noneMatch(p->p.y()==base),"wall does not overwrite quartz roof with smooth stone");
    Pos lost=live.keySet().iterator().next();live.remove(lost);
    ok(!ShellPlacement.supportedByLowerRoof(t,floor,sel,view),"one missing lower-roof tile blocks wall purchase");
    ok(ShellPlacement.supportedByLowerRoof(t,0,sel,view),"starter F0 wall unaffected by upper roof rule");
    // A completed F1 floor is itself a sound structural slab at the same
    // Y level as the old F0 roof; it must not make F1 wall impossible.
    live.put(lost,Material.FLOOR);
    ok(ShellPlacement.supportedByLowerRoof(t,floor,sel,view),"paid upper deck can support a wall without requiring a second floor block");
    ok(ShellPlacement.wallWithAccessWalkway(t,floor,sel,view).keySet().stream()
        .noneMatch(p->p.y()==base),"wall does not overwrite an existing F1 deck either");
    try{
      String adapter=java.nio.file.Files.readString(java.nio.file.Path.of(
        "src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java"));
      ok(adapter.contains("if(!ShellPlacement.supportedByLowerRoof(t,ctx.floor(),sel,view))"),
        "server payment path rechecks lower-roof support; no stale-menu bypass");
    }catch(java.io.IOException e){throw new AssertionError(e);}
    System.out.println("PASS "+n+" physical F0 roof / F1 wall preflight tests");
  }
  public static void main(String[] args){run();}
}
