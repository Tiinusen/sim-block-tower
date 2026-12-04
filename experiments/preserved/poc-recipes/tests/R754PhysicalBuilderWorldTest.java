package com.simblocktower.minecraft;
import java.util.*;
import com.simblocktower.core.*;
import com.simblocktower.core.TowerWorld.Tower;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.npc.villager.Villager;
/** End-to-end real builder-step adapter using the same AABB and walking engine
 * as the traffic tests, with no simulated teleportation or forced completion. */
public final class R754PhysicalBuilderWorldTest {
 static int checks;
 static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static Tower tower(){var t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"New",new Geometry.Pos(0,64,8),2500,45);
  t.centeredCore=true;t.receptionStyle=3;t.receptionBuilt=true;return t;}
 static ServerLevel ground(Tower t){ServerLevel l=new ServerLevel();
  for(int x=t.minX;x<=t.maxX;x++)for(int z=t.frontZ()-2;z<=t.frontZ()+Geometry.DEPTH+1;z++)
   l.setBlock(new BlockPos(x,t.core.y(),z),Blocks.SMOOTH_STONE.defaultBlockState(),3);
  l.setBlock(ReceptionLayout.at(ReceptionPlan.treasury(t)),Blocks.CHEST.defaultBlockState(),3);return l;}
 static void constructorSequence(){
  Tower t=tower();ServerLevel l=ground(t);
  ReceptionServices.ensure(l,t);Villager builder=ReceptionServices.find(l,t);
  ok(builder!=null,"Builder exists");
  ok(builder.getZ()<t.frontZ()||builder.getZ()>=t.frontZ()+Geometry.DEPTH,
   "Builder starts outside the construction zone, not in an unfinished counter");
  ok(l.getBlockState(new BlockPos(t.core.x()-2,t.core.y()+1,t.frontZ())).isAir(),
   "Arch has not appeared for free");
  List<ReceptionPlan.Fixture> arches=ReceptionPlan.fixtures(t).stream().filter(f->
   f.kind()==ReceptionPlan.Cell.ENTRANCE_POST||f.kind()==ReceptionPlan.Cell.ENTRANCE_BEAM).toList();
  int moved=0;boolean firstReceptionBeforeArch=false,rearBeforeFront=false;
  for(int tick=0;tick<20000&&!ReceptionLayout.complete(l,t);tick++){
   int previous=builder.moves;
   ReceptionLayout.builderStep(l,t,builder);
   if(builder.moves>previous)moved++;
   boolean archesReady=arches.stream().allMatch(f->!l.getBlockState(ReceptionLayout.at(f.pos())).isAir());
   boolean receptionStarted=ReceptionPlan.fixtures(t).stream().filter(f->
    f.kind()!=ReceptionPlan.Cell.ENTRANCE_POST&&f.kind()!=ReceptionPlan.Cell.ENTRANCE_BEAM)
    .anyMatch(f->!l.getBlockState(ReceptionLayout.at(f.pos())).isAir());
   if(receptionStarted&&!archesReady)firstReceptionBeforeArch=true;
   boolean rearStarted=arches.stream().filter(f->f.pos().z()==t.frontZ()+Geometry.DEPTH-1)
     .anyMatch(f->!l.getBlockState(ReceptionLayout.at(f.pos())).isAir());
   boolean frontDone=arches.stream().filter(f->f.pos().z()==t.frontZ())
     .allMatch(f->!l.getBlockState(ReceptionLayout.at(f.pos())).isAir());
   if(rearStarted&&!frontDone)rearBeforeFront=true;
  }
  System.out.println("R754 builder complete="+ReceptionLayout.complete(l,t)+" steps="+moved+" worldBlocks="+l.blocks.size());
  ok(ReceptionLayout.complete(l,t),"Builder must finish without being killed or teleported");
  ok(!firstReceptionBeforeArch,"Both entrance arches completed before reception begins");
  ok(!rearBeforeFront,"Foreman completes the nearest full arch before starting the opposite arch");
  long fences=ReceptionPlan.fixtures(t).stream().filter(f->f.kind()==ReceptionPlan.Cell.CORNER_POST).count();
  ok(fences==4,"only one spruce fence block per reception corner, not a tall fence column");
  ok(ReceptionPlan.fixtures(t).stream().filter(f->f.kind()==ReceptionPlan.Cell.REGISTER)
      .allMatch(f->l.getBlockState(ReceptionLayout.at(f.pos())).is(Blocks.BELL)),
      "all four reception fixtures install their assigned custom bell block");
  ok(moved>20&&builder.teleports==0,"Builder walks real path with no teleport");
  BlockPos broken=ReceptionLayout.at(ReceptionPlan.fixtures(t).stream().filter(f->
   f.kind()==ReceptionPlan.Cell.CORNER_POST).findFirst().orElseThrow().pos());
  l.setBlock(broken,Blocks.AIR.defaultBlockState(),3);
  for(int tick=0;tick<10000&&!ReceptionLayout.complete(l,t);tick++)ReceptionLayout.builderStep(l,t,builder);
  ok(ReceptionLayout.complete(l,t),"Builder repairs the missing spruce corner");
  ReceptionServices.ensure(l,t);
  Villager cashier=ReceptionServices.findCashier(l,t);
  ok(cashier!=null,"Cashier arrives after construction instead of inside an unfinished desk");
  BlockPos workstation=ReceptionLayout.at(ReceptionPlan.station(t,"cashier"));
  for(int tick=0;tick<4500&&cashier.distanceToSqr(workstation.getX()+.5,workstation.getY(),workstation.getZ()+.5)>.17;tick++)
      ReceptionServices.walkCashierHome(l,t);
  System.out.println("CASHIER arrival="+cashier.getX()+","+cashier.getZ()+" goal="+workstation.getX()+","+workstation.getZ());
  ok(cashier.distanceToSqr(workstation.getX()+.5,workstation.getY(),workstation.getZ()+.5)<.17,
      "Cashier physically navigates through the reception to its service station");
  ok(cashier.teleports==0,"Cashier never teleports from the entrance to the desk");
 }
 static void snowBiomeArrival(){
  Tower t=tower();ServerLevel l=ground(t);
  var sites=ReceptionServices.exteriorCandidates(t,"builder");
  for(BlockPos p:sites)l.setBlock(p,Blocks.SNOW.defaultBlockState(),3);
  // The only terrain change allowed is shallow snow at an actual exterior
  // entrance landing. No other snow, player structures or containers move.
  BlockPos protectedSnow=new BlockPos(t.minX,t.core.y()+1,t.frontZ()-2);
  l.setBlock(protectedSnow,Blocks.SNOW.defaultBlockState(),3);
  ReceptionServices.ensure(l,t);
  Villager builder=ReceptionServices.find(l,t);
  ok(builder!=null,"Builder spawns through the outside entrance in a snow biome");
  ok(l.getBlockState(builder.blockPosition()).isAir(),"single snowy landing safely cleared");
  ok(l.getBlockState(protectedSnow).is(Blocks.SNOW),"unrelated snowy terrain untouched");
  for(int i=0;i<20000&&!ReceptionLayout.complete(l,t);i++)ReceptionLayout.builderStep(l,t,builder);
  ok(ReceptionLayout.complete(l,t)&&builder.teleports==0,
     "Builder walks in from snowy exterior and completes both arches and reception");
 }
 static void blockedLocation(){
  Tower t=tower();ServerLevel l=ground(t);ReceptionServices.ensure(l,t);Villager builder=ReceptionServices.find(l,t);
  BlockPos blocked=ReceptionLayout.at(ReceptionPlan.fixtures(t).getFirst().pos());
  l.setBlock(blocked,Blocks.STONE_BRICKS.defaultBlockState(),3);
  int built=0;
  for(int i=0;i<1500;i++)ReceptionLayout.builderStep(l,t,builder);
  for(var fixture:ReceptionPlan.fixtures(t))if(!l.getBlockState(ReceptionLayout.at(fixture.pos())).isAir() &&
   !ReceptionLayout.at(fixture.pos()).equals(blocked))built++;
  ok(l.getBlockState(blocked).is(Blocks.STONE_BRICKS),"Foreign block preserved");
  ok(built>3,"Other reachable fixtures built while one site is obstructed");
  l.setBlock(blocked,Blocks.AIR.defaultBlockState(),3);
  for(int i=0;i<20000&&!ReceptionLayout.complete(l,t);i++)ReceptionLayout.builderStep(l,t,builder);
  if(!ReceptionLayout.complete(l,t)){
   System.out.println("Blocked-retry stuck builder="+builder.getX()+","+builder.getZ()+" moves="+builder.moves);
   for(var f:ReceptionPlan.fixtures(t)){
    var b=l.getBlockState(ReceptionLayout.at(f.pos()));
    if(b.isAir())System.out.println("Still missing "+f.kind()+" at "+f.pos());
   }
  }
  ok(ReceptionLayout.complete(l,t),"Blocked fixture is retried after being cleared without killing Builder");
 }
 public static void main(String[] args){constructorSequence();blockedLocation();snowBiomeArrival();
  System.out.println("PASS "+checks+" R7.54 physical Builder introduction, arches-first, obstruction, recovery, repair");}
}
