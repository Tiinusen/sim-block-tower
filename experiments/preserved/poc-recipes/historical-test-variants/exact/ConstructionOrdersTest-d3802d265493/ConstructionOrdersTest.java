import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Material;
import com.simblocktower.core.TowerWorld.*;
import java.nio.file.*;
import java.util.*;

public final class ConstructionOrdersTest {
 static int checks;
 static void ok(boolean pass,String description){checks++;if(!pass)throw new AssertionError(description);}
 static void fails(Runnable test,String text){boolean failed=false;try{test.run();}catch(IllegalArgumentException|IllegalStateException e){failed=true;}ok(failed,text);}
 static void pendingShellWorkflow(){
  Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Shell UI plans",new Pos(0,64,8),8000,60);
  t.centeredCore=true;
  TowerWorld.WorldView physical=new TowerWorld.WorldView(){
   public Material read(Pos p){return Material.AIR;}
   public boolean canPlace(Pos p,Material m){return true;}
   public void put(Pos p,Material m){}
  };
  var left=new ShellPlacement.Selection(ShellPlacement.Face.LEFT,t.minX,t.minX,t.maxX);
  var right=new ShellPlacement.Selection(ShellPlacement.Face.RIGHT,t.maxX,t.minX,t.maxX);
  var L=ConstructionOrders.enqueue(t,ConstructionOrders.Type.SHELL,null,0,500,ShellPlacement.wallWithFooting(t,0,left));
  var R=ConstructionOrders.enqueue(t,ConstructionOrders.Type.SHELL,null,0,500,ShellPlacement.wallWithFooting(t,0,right));
  var predicted=ConstructionOrders.plannedShell(t,physical);
  ok(ShellPlacement.sideComplete(t,0,t.minX,predicted)&&ShellPlacement.sideComplete(t,0,t.maxX,predicted),
      "two separately paid but unfinished side walls permit facade purchase");
  ok(!ShellPlacement.sideComplete(t,0,t.minX,physical),
      "actual-world safety and certification still require installed blocks");
  var section=ShellPlacement.section(t,0,t.core.x(),predicted);
  var front=new ShellPlacement.Selection(ShellPlacement.Face.FRONT,0,section.leftX(),section.rightX());
  var rear=new ShellPlacement.Selection(ShellPlacement.Face.REAR,0,section.leftX(),section.rightX());
  ConstructionOrders.enqueue(t,ConstructionOrders.Type.SHELL,null,0,250,ShellPlacement.wallWithFooting(t,0,front));
  ConstructionOrders.enqueue(t,ConstructionOrders.Type.SHELL,null,0,250,ShellPlacement.wallWithFooting(t,0,rear));
  predicted=ConstructionOrders.plannedShell(t,physical);
  ok(ShellPlacement.enclosed(t,0,section,predicted),
      "all four paid walls allow ordering floor before any finished physical wall");
  ok(!ShellPlacement.enclosed(t,0,section,physical),
      "unfinished walls never pass physical enclosure inspection");
 }
 public static void main(String[] args)throws Exception{
  UUID player=UUID.randomUUID();Universe sim=new Universe();Tower t=new Tower(UUID.randomUUID(),player,"Construction test",new Pos(0,64,8),10000,80);
  t.centeredCore=true;sim.towers.put(t.id,t);
  int front=t.frontZ();Pos left=new Pos(-1,65,front+6),right=new Pos(1,65,front+6),floor=new Pos(0,64,front+6);
  Map<Pos,Material> a=new LinkedHashMap<>();a.put(floor,Material.FLOOR);a.put(right,Material.WALL);a.put(left,Material.WALL);
  var first=ConstructionOrders.enqueue(t,ConstructionOrders.Type.SHELL,null,0,120,a);
  ok(first.paid==120&&first.remaining()==3&&first.crewSlot==0,
    "once-priced order with first persistent crew identity");
  ok(first.cells.get(0).pos().equals(left)&&first.cells.get(1).pos().equals(right),"wall-before-floor priority and deterministic sorted order");
  fails(()->ConstructionOrders.enqueue(t,ConstructionOrders.Type.SHELL,null,0,120,Map.of(right,Material.WALL)),"no second charge for same pending cell");
  first.finished.add(left);
  Map<Pos,Material> next=new LinkedHashMap<>();next.put(new Pos(2,65,front+6),Material.WALL);
  var second=ConstructionOrders.enqueue(t,ConstructionOrders.Type.SHELL,null,0,30,next);
  ok(first.remaining()==2&&second.remaining()==1&&t.constructionJobs.size()==2
    &&second.crewSlot!=first.crewSlot,"next blueprint reserves its own team while the first remains queued");
  Map<Pos,Material> transitPlan=Map.of(new Pos(0,66,front+14),Material.AIR,
      new Pos(0,65,front+14),Material.STAIR);
  var transit=ConstructionOrders.enqueue(t,ConstructionOrders.Type.TRANSIT,null,0,240,transitPlan);
  transit.transitAnchorX=2;transit.transitEscalator=true;transit.transitUp=false;
  ok(transit.remaining()==2&&transit.crewSlot!=second.crewSlot,
    "stair work has its own persistent builder identity");
  t.constructionWorkers.put(0,UUID.randomUUID());
  t.constructionWorkers.put(1,UUID.randomUUID());
  t.constructionWorkers.put(2,UUID.randomUUID());
  Path tmp=Files.createTempDirectory("construction-v21").resolve("tower.dat");
  try{
   BinaryStore.save(tmp,sim);Universe loaded=BinaryStore.load(tmp);Tower again=loaded.towers.get(t.id);
   ok(again!=null&&again.constructionJobs.size()==3,"v21 retains three independently funded jobs");
   var resumed=again.constructionJobs.get(first.id);
   ok(resumed!=null&&resumed.paid==120&&resumed.remaining()==2&&resumed.finished.contains(left),"finished work survives restart and is not billed again");
   ok(resumed.crewSlot==first.crewSlot&&again.constructionJobs.get(second.id).crewSlot==second.crewSlot,
       "each paid order's crew identity survives save/load");
   ok(again.constructionWorkers.size()==3&&again.constructionWorkers.containsKey(1)&&again.constructionWorkers.containsKey(2),"unloaded workers remain identity-bound, not duplicated");
   ok(ConstructionOrders.unfinished(again).size()==5,"paid projection survives removal or movement of blueprint item");
  }finally{Files.deleteIfExists(tmp);Files.deleteIfExists(tmp.resolveSibling("tower.dat.bak"));Files.deleteIfExists(tmp.getParent());}
  pendingShellWorkflow();
  System.out.println("PASS "+checks+" paid construction queue, independent crews, predicted Shell, and v21 save/reload");
 }
}
