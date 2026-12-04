import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Material;
import com.simblocktower.core.ConstructionOrders.*;
import java.util.*;

public final class WorksiteObstructionPolicyTest {
  private static int n;
  static void yes(boolean ok,String description){n++;if(!ok)throw new AssertionError(description);}
  public static void main(String[] args){
    Set<Pos> cells=new HashSet<>(List.of(new Pos(3,65,8),new Pos(4,65,8),new Pos(4,66,8)));
    yes(WorksiteObstructionPolicy.overlaps(cells,3.84,65,8.5),"body overlaps adjacent cell even when feet report x=3");
    yes(WorksiteObstructionPolicy.overlaps(cells,4.02,65,8.5),"body overlaps two pending block cells");
    yes(!WorksiteObstructionPolicy.overlaps(cells,2.5,65,8.5),"centered actor in x=2 does not overlap x=3");
    yes(WorksiteObstructionPolicy.near(cells,2.5,65,8.5),"one adjacent cell triggers stationary-actor proactive check");
    yes(!WorksiteObstructionPolicy.near(cells,1.5,65,8.5),"two cells away is clear");
    yes(!WorksiteObstructionPolicy.overlaps(cells,3.5,66.96,8.5),"block below feet does not count as body collision");
    yes(WorksiteObstructionPolicy.overlaps(cells,4.5,65,8.5),"planned head-level block is occupied");
    yes(WorksiteObstructionPolicy.escapeDisplacement(2,8,7,8),"five-block straight escape");
    yes(!WorksiteObstructionPolicy.escapeDisplacement(2,8,3,9),"diagonal nudge is not an escape");
    yes(!WorksiteObstructionPolicy.escapeDisplacement(2,8,8,8),"six-block jump forbidden");
    Job job=new Job(UUID.randomUUID(),Type.SHELL,null,0,0,List.of(
      new Cell(new Pos(3,65,8),Material.WALL,Phase.FACADES),
      new Cell(new Pos(3,64,8),Material.AIR,Phase.FLOOR)));
    yes(WorksiteObstructionPolicy.unfinishedSolidCells(job).size()==1,"air cutout is not a planned solid");
    yes(WorksiteObstructionPolicy.unfinishedRemovals(job).contains(new Pos(3,64,8)),
      "pending elevator cap removal is indexed separately");
    yes(WorksiteObstructionPolicy.overFutureHole(WorksiteObstructionPolicy.unfinishedRemovals(job),
      3.5,65,8.5),"standing above a future shaft hole is hazardous");
    yes(!WorksiteObstructionPolicy.overFutureHole(WorksiteObstructionPolicy.unfinishedRemovals(job),
      5.5,65,8.5),"standing two blocks from planned cutout is safe");
    job.finished.add(new Pos(3,65,8));
    yes(WorksiteObstructionPolicy.unfinishedSolidCells(job).isEmpty(),"finished cells release exclusion");
    NpcStallMonitor timer=new NpcStallMonitor();UUID id=UUID.randomUUID();
    yes(!timer.stagnant(id,1.5,65,1.5,0),"first observation does not trigger");
    for(int t=1;t<60;t++)yes(!timer.stagnant(id,1.5+(t%2)*.1,65,1.5,t),"jitter must not reset clock or trigger early");
    yes(timer.stagnant(id,1.56,65,1.5,60),"three seconds of oscillation is stuck");
    yes(!timer.stagnant(id,2.2,65,1.5,61),"real movement resets anchor");
    yes(!timer.stagnant(id,2.2,65,1.5,120),"after progress, wait full new interval");
    yes(timer.stagnant(id,2.2,65,1.5,121),"recheck after new interval");
    timer.forget(id);yes(!timer.stagnant(id,2.2,65,1.5,200),"dead actor state removed");
    System.out.println("PASS "+n+" world-cell AABB and NPC progress tests");
  }
}
