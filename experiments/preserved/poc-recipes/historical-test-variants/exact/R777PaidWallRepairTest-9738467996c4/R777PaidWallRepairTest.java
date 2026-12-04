import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Material;
import com.simblocktower.core.TowerWorld.*;
import com.simblocktower.core.ShellPlacement.*;
import java.util.*;
import java.nio.file.*;
/** A paid internal wall is repairable after completion AND after the
 * rolling job history is pruned. Player-built partitions remain unowned. */
public final class R777PaidWallRepairTest {
  static int checks;
  static void ok(boolean b,String msg){checks++;if(!b)throw new AssertionError(msg);}
  static class Cells implements WorldView {
    final Map<Pos,Material> data=new HashMap<>();
    public Material read(Pos p){return data.getOrDefault(p,Material.AIR);}
    public void put(Pos p,Material m){data.put(p,m);}
    public boolean canPlace(Pos p,Material m){return read(p)==Material.AIR;}
  }
  public static void main(String[] args)throws Exception{
    Universe u=new Universe();Tower t=u.create(UUID.randomUUID(),"paid wall registry",new Pos(0,64,8),-64,2048);
    Cells world=new Cells();int f=0,x=t.core.x()+2;
    Selection wall=new Selection(Face.RIGHT,x,t.minX,t.maxX);
    var plan=ShellPlacement.wallWithAccessWalkway(t,f,wall,world);
    var order=ConstructionOrders.enqueue(t,ConstructionOrders.Type.SHELL,null,f,100,plan);
    ok(!ConstructionOrders.recordCompletedWall(t,order),"uncommissioned not owned");
    order.commissioned=true;ok(ConstructionOrders.recordCompletedWall(t,order),"completed purchased wall owns its X");
    for(var e:plan.entrySet())world.put(e.getKey(),e.getValue());
    Pos hole=new Pos(x,t.core.y()+2,t.frontZ()+8);world.data.remove(hole);
    ok(MaintenancePlanner.structure(t,world,f,x,1,250).stream().anyMatch(j->j.at().equals(hole)
      &&j.action()==MaintenancePlanner.Action.REPAIR_SHELL),"maintenance repairs a paid inner wall");
    int notOwned=x+1;world.put(new Pos(notOwned,t.core.y()+2,t.frontZ()+8),Material.WALL);
    ok(MaintenancePlanner.structure(t,world,f,notOwned,1,250).isEmpty(),
      "player's unregistered stone is never repairable");
    Path temp=Files.createTempDirectory("sbt-r777-wall-").resolve("simulation.dat");
    try{
      BinaryStore.save(temp,u);Universe recovered=BinaryStore.load(temp);
      Tower restored=recovered.towers.get(t.id);
      ok(restored!=null&&restored.paidWallColumns.get(f).contains(x),
        "paid wall registry survives V23 save and load");
      restored.constructionJobs.clear();
      ok(MaintenancePlanner.structure(restored,world,f,x,1,250).stream()
        .anyMatch(j->j.at().equals(hole)),"repair works even after job receipt retirement");
    }finally{Files.deleteIfExists(temp);Files.deleteIfExists(temp.resolveSibling("simulation.dat.bak"));Files.deleteIfExists(temp.getParent());}
    // A shared hallway with real supporting floors on both sides stays open.
    for(int dz=14;dz<=15;dz++)for(int xx:new int[]{x-1,x+1})
      world.put(new Pos(xx,t.core.y(),t.frontZ()+dz),Material.FLOOR);
    Pos opened=new Pos(x,t.core.y()+1,t.frontZ()+14);world.data.remove(opened);
    ok(MaintenancePlanner.structure(t,world,f,x,1,250).stream().noneMatch(j->j.at().equals(opened)),
      "intentional shared hallway doorway remains open");
    System.out.println("PASS "+checks+" persistent purchased-wall ownership and repairs");
  }
}
