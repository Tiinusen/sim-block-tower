import java.util.*;
import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.*;
import com.simblocktower.core.TransitSystem.*;
import com.simblocktower.core.TowerWorld.*;

/** Regressions for first basement stair and a minimal underground landing. */
public final class BasementStairTest {
  static int n;
  static void check(boolean b,String label){ n++; if(!b)throw new AssertionError(label); }
  public static void main(String[] args) throws Exception {
    Universe world=new Universe();
    Tower tower=world.create(UUID.randomUUID(),"Basement",new Pos(0,80,0),-64,2048);
    int x=tower.core.x()+1;
    tower.shellColumns.computeIfAbsent(0,k->new TreeSet<>()).add(x);
    var plan=StairExcavation.plan(tower,0,false,x);
    check(plan.lowerFloor()==-1&&plan.upperFloor()==0,"Lobby must connect to B1");
    check(plan.clear().size()<=8,"Excavation too wide");
    check(plan.clear().stream().allMatch(a->a.x()==x),"Excavation outside one X column");
    check(plan.clear().stream().allMatch(a->a.z()==tower.frontZ()+14||a.z()==tower.frontZ()+15),"Out of corridor");
    check(plan.clear().stream().anyMatch(a->a.y()==tower.core.y()),"Lobby slab not opened");
    check(plan.clear().stream().anyMatch(a->a.y()==tower.core.y()-4),"Basement headroom not cleared");
    check(plan.landing().y()==tower.core.y()-5,"Basement floor landing wrong Y");
    check(plan.marker().y()==tower.core.y()-4,"Lower marker wrong Y");
    check(!tower.contains(new Pos(x,tower.core.y()-6,plan.landing().z())),"Protect only B1, no deeper land");
    check(tower.contains(plan.marker()),"Basement marker must be inside tower zone");
    Link stairs=TransitSystem.register(tower,Type.STAIR,x,-1,Direction.BOTH,true);
    check(stairs.lowerFloor()==-1,"Basement link rejected");
    check(TransitSystem.supported(tower,x,-1),"Basement route endpoint unsupported");
    check(TransitSystem.plan(tower,new Node(0,x),new Node(-1,x)).reachable(),"Downstairs route missing");
    check(TransitSystem.plan(tower,new Node(-1,x),new Node(0,x)).reachable(),"Upstairs route missing");
    var other=StairExcavation.plan(tower,0,true,x);
    check(other.lowerFloor()==0,"Upward stairs changed floor");
    check(!other.clear().contains(new Pos(x,tower.core.y()+1,tower.frontZ()+TransitSystem.CORRIDOR_STAIR_Z)),
          "Building stairs UP must preserve the original Stair Block");
    check(!plan.clear().contains(new Pos(x,tower.core.y()+1,tower.frontZ()+TransitSystem.CORRIDOR_STAIR_Z)),
          "Building stairs DOWN must preserve the original Stair Block");
    try { StairExcavation.plan(tower,-1,false,x); throw new AssertionError("B2 constructed without shell policy"); }
    catch(IllegalArgumentException ok){ n++; }
    java.nio.file.Path file=java.nio.file.Files.createTempFile("sbt-basement-", ".dat");
    try { BinaryStore.save(file,world); Tower restored=BinaryStore.load(file).towers.values().iterator().next();
      check(restored.transitLinks.values().iterator().next().lowerFloor()==-1,"Basement link lost in save");
    } finally { java.nio.file.Files.deleteIfExists(file); }
    System.out.println("PASS "+n+" basement stair planning/persistence checks");
  }
}
