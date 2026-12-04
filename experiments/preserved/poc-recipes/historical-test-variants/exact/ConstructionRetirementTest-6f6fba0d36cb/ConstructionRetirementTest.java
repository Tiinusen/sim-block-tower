import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Material;
import com.simblocktower.core.TowerWorld.*;
import java.util.*;
import java.nio.file.*;
/** Regression: many successfully finished jobs must not make save/load fail.
 * A builder still returning home or any unpaid/uncommissioned remainder is safe. */
public final class ConstructionRetirementTest{
 static int checks;
 static void ok(boolean value,String msg){checks++;if(!value)throw new AssertionError(msg);}
 public static void main(String[] args)throws Exception{
  Universe world=new Universe();Tower tower=new Tower(UUID.randomUUID(),UUID.randomUUID(),
      "Long-lived construction",new Pos(0,64,8),5_000_000,60);
  tower.centeredCore=true;world.towers.put(tower.id,tower);
  Pos x=tower.at(0,0,1,5);UUID last=null;
  for(int i=0;i<2_150;i++){
   var done=ConstructionOrders.enqueue(tower,ConstructionOrders.Type.SHELL,null,0,100,Map.of(x,Material.WALL));
   done.finished.add(x);done.commissioned=true;last=done.id;
  }
  ok(tower.constructionJobs.size()<=ConstructionOrders.RECENT_COMPLETED_JOBS+1,
      "completed work does not grow without limit");
  ok(tower.constructionJobs.containsKey(last),"recent receipt still inspectable");
  var returning=ConstructionOrders.enqueue(tower,ConstructionOrders.Type.ROOM,null,0,120,
      Map.of(tower.at(1,0,1,5),Material.WALL));
  returning.finished.add(returning.cells.getFirst().pos());returning.commissioned=true;
  tower.constructionWorkers.put(returning.crewSlot*3+1,UUID.randomUUID());
  var pending=ConstructionOrders.enqueue(tower,ConstructionOrders.Type.SHELL,null,0,220,
      Map.of(tower.at(-1,0,1,5),Material.WALL));
  for(int i=0;i<200;i++){
   var old=ConstructionOrders.enqueue(tower,ConstructionOrders.Type.SHELL,null,0,1,Map.of(x,Material.WALL));
   old.finished.add(x);old.commissioned=true;
  }
  ConstructionOrders.pruneRetired(tower,12);
  ok(tower.constructionJobs.containsKey(returning.id),"commissioned job retained until last worker exits");
  ok(tower.constructionJobs.containsKey(pending.id),"unfinished paid order never pruned");
  ok(tower.constructionJobs.size()<=14,"stale jobs are pruned before snapshot limit");
  Path dir=Files.createTempDirectory("sbt-retired-jobs");Path file=dir.resolve("tower.dat");
  try{
   BinaryStore.save(file,world);
   Tower loaded=BinaryStore.load(file).towers.get(tower.id);
   ok(loaded!=null,"long-lived tower reloads");
   ok(loaded.constructionJobs.containsKey(returning.id),"returning team identity survives reload");
   ok(loaded.constructionJobs.containsKey(pending.id),"pending job identity survives reload");
   ok(loaded.constructionWorkers.containsKey(returning.crewSlot*3+1),"worker UUID survives reload");
  }finally{
   Files.deleteIfExists(file);Files.deleteIfExists(dir.resolve("tower.dat.bak"));Files.deleteIfExists(dir);
  }
  tower.constructionWorkers.clear();ConstructionOrders.pruneRetired(tower,0);
  ok(!tower.constructionJobs.containsKey(returning.id),"finished job retires after crew leaves");
  ok(tower.constructionJobs.containsKey(pending.id),"unfinished order still protected");
  System.out.println("PASS "+checks+" construction retirement/persistence checks (2150+200 prior jobs)");
 }
}
