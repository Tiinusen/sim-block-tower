package com.simblocktower.minecraft;
import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.*;
import com.simblocktower.core.TowerWorld.*;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;

/** Explicit heavyweight opt-in stress: the entire actual Express physical
 * blueprint for floors F1..F15 is paid once and placed by real crew ticks. */
public final class FullExpressBuildWorldTest {
 public static void main(String[] args){
  Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Full F15",new Pos(0,64,8),999999,60);
  t.minX=-20;t.maxX=20;t.centeredCore=true;t.receptionBuilt=true;t.receptionStyle=1;
  ServerLevel level=new ServerLevel();
  for(int x=t.minX;x<=t.maxX;x++)for(int z=t.frontZ()-2;z<=t.frontZ()+Geometry.DEPTH+1;z++)
   level.setBlock(new BlockPos(x,t.core.y(),z),Blocks.SMOOTH_STONE.defaultBlockState(),3);
  var v=new MinecraftWorldView(level,t.core.y(),t.frontZ(),t);
  Room lobby=new Room(UUID.randomUUID(),Kind.ELEVATOR_EXPRESS,-12,0);
  lobby.status=Status.ACTIVE;lobby.everActive=true;t.rooms.put(lobby.id,lobby);
  for(var c:t.plan(lobby).entrySet()){
   Material kind=c.getValue();
   if(kind==Material.FREE||kind==Material.AIR||kind==Material.ELEVATOR_CAR){
     level.setBlock(MinecraftWorldView.bp(c.getKey()),Blocks.AIR.defaultBlockState(),3);
   }else if(kind!=Material.ELEVATOR_DOOR)v.put(c.getKey(),kind);
  }
  Map<Pos,Material> paid=new LinkedHashMap<>();
  for(int f=1;f<=15;f++){
   Room section=new Room(UUID.randomUUID(),Kind.ELEVATOR_EXPRESS,-12,f);
   if(f==15){section.status=Status.PARTIAL;t.rooms.put(section.id,section);}
   paid.putAll(t.plan(section));
  }
  var job=ConstructionOrders.enqueue(t,ConstructionOrders.Type.ELEVATOR,null,1,45000,paid);
  job.liftKind=Kind.ELEVATOR_EXPRESS;
  int expected=job.cells.size(),completeAt=-1;
  var crew=new ConstructionCrew();var transport=new TowerVisitorTraffic();
  for(int tick=0;tick<60000&&!job.commissioned;tick++){
   crew.tick(level,Map.of(t.id,t),transport,tick,Runnable::run,(tower,order,world)->{},(tower,at,actual)->false);
   if(tick%1000==0)System.out.println("FULL EXPRESS tick="+tick+" blocks="+job.finished.size()+"/"+expected);
   if(job.commissioned)completeAt=tick;
  }
  if(!job.commissioned||job.finished.size()!=expected)
   throw new AssertionError("F0 to F15 whole Express job stuck: "+job.finished.size()+"/"+expected);
  Map<String,Integer> differences=new TreeMap<>();int count=0;
  for(var cell:job.cells){
   Material actual=v.read(cell.pos());
   if(actual!=cell.material()){
    String key=cell.material()+" -> "+actual;
    differences.merge(key,1,Integer::sum);
    if(count++<18)System.out.println("MISMATCH "+cell.pos()+" expected="+cell.material()+" actual="+actual+" raw="+level.getBlockState(MinecraftWorldView.bp(cell.pos())).getBlock());
   }
  }
  if(count>0)throw new AssertionError("Finished different material "+count+" cells out of "+expected+" breakdown "+differences);
  System.out.println("PASS F0->F15 FULL express physical world complete at tick "+completeAt+", cells="+expected);
 }
}
