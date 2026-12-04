package com.simblocktower.minecraft;
import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.TowerWorld.*;
import com.simblocktower.core.RoomTemplate.*;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
/** A new F2 lift must be built from a reachable, real F1 landing, not an
 * imaginary cabin stop on F2. This verifies staging without teleporting. */
public final class BuilderLiftStagingTest {
 static int assertions;
 static void ok(boolean condition,String label){assertions++;if(!condition)throw new AssertionError(label);}
 public static void main(String[] args){
  Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Staging",new Pos(0,64,8),20000,45);
  t.centeredCore=true;t.receptionBuilt=true;t.receptionStyle=1;
  ServerLevel level=new ServerLevel();
  int corridor=t.frontZ()+Geometry.CORRIDOR_START_Z;
  for(int floor=0;floor<=1;floor++)
   for(int x=t.minX;x<=t.maxX;x++)
    for(int dz=Geometry.CORRIDOR_START_Z;dz<=Geometry.CORRIDOR_END_Z;dz++)
     level.setBlock(new BlockPos(x,Geometry.floorY(t.core.y(),floor),t.frontZ()+dz),
       Blocks.SMOOTH_STONE.defaultBlockState(),3);
  Pos above=t.at(0,2,1,12);
  var lift=ConstructionOrders.enqueue(t,ConstructionOrders.Type.ELEVATOR,null,2,200,Map.of(above,Material.WALL));
  lift.liftKind=Kind.ELEVATOR_SERVICE;
  var shell=ConstructionOrders.enqueue(t,ConstructionOrders.Type.SHELL,null,2,100,Map.of(above.plus(1,0,0),Material.WALL));
  ok(ConstructionCrew.liftStagingFloor(level,t,lift,lift.cells.getFirst())==2,
    "F1 bare floor without transit is not a valid destination");
  var f1=new Room(UUID.randomUUID(),Kind.ELEVATOR_SERVICE,0,1);
  f1.status=Status.ACTIVE;f1.everActive=true;t.rooms.put(f1.id,f1);
  var f0=new Room(UUID.randomUUID(),Kind.ELEVATOR_SERVICE,0,0);
  f0.status=Status.ACTIVE;f0.everActive=true;t.rooms.put(f0.id,f0);
  ok(ConstructionCrew.liftStagingFloor(level,t,lift,lift.cells.getFirst())==1,
    "new F2 station built from supported, registered F1 landing");
  ok(ConstructionCrew.liftStagingFloor(level,t,shell,shell.cells.getFirst())==2,
    "ordinary shell workers are not granted remote floor staging");
  for(int x=t.minX;x<=t.maxX;x++)
   for(int dz=Geometry.CORRIDOR_START_Z;dz<=Geometry.CORRIDOR_END_Z;dz++)
    level.setBlock(new BlockPos(x,Geometry.floorY(t.core.y(),1),t.frontZ()+dz),
       Blocks.AIR.defaultBlockState(),3);
  ok(ConstructionCrew.liftStagingFloor(level,t,lift,lift.cells.getFirst())==2,
    "removed F1 floor voids staging: no phantom scaffold");
  System.out.println("PASS "+assertions+" F2 lift staging / floor / transport guards");
 }
}
