package com.simblocktower.minecraft;
import com.simblocktower.core.*;
import com.simblocktower.core.TowerWorld.Tower;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
/** Compile/execute the REAL GroundWorks against a small Minecraft 26.3-style
 * fake world to ensure the undeployed core disappears and legacy chest is safe.
 */
public final class R754GroundWorksWorldTest {
 static int n;static void ok(boolean c,String message){n++;if(!c)throw new AssertionError(message);}
 static Tower tower(){Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Site",new Geometry.Pos(0,64,8),5000,120);t.centeredCore=true;return t;}
 static ServerLevel terrain(Tower t){ServerLevel l=new ServerLevel();
  for(int x=t.minX;x<=t.maxX;x++)for(int z=t.frontZ();z<t.frontZ()+Geometry.DEPTH;z++){
   l.setBlock(new BlockPos(x,t.core.y()-1,z),Blocks.DIRT.defaultBlockState(),3);
   l.setBlock(new BlockPos(x,t.core.y(),z),Blocks.GRASS_BLOCK.defaultBlockState(),3);
  }return l;
 }
 static void deployedCoreRemoved(){
  Tower t=tower();ServerLevel l=terrain(t);
  BlockPos provisional=new BlockPos(t.core.x(),t.core.y()+1,t.core.z());
  l.setBlock(provisional,Blocks.TOWER_CORE.defaultBlockState(),3);
  var change=GroundWorks.planSite(l,t,t.minX,t.maxX,provisional);
  ok(change.stream().anyMatch(row->row.pos().equals(provisional)&&row.after().isAir()),
     "new Tower Core must be explicitly cleared from Y1");
  GroundWorks.apply(l,change);
  ok(l.getBlockState(provisional).isAir(),"no solid hidden core above recessed money chest");
  BlockPos treasury=ReceptionLayout.at(ReceptionPlan.treasury(t));
  t.receptionStyle=3;
  treasury=ReceptionLayout.at(ReceptionPlan.treasury(t));
  ok(treasury.equals(new BlockPos(t.core.x(),t.core.y(),t.core.z())),"new chest physical Y0, logical core fixed");
  ok(l.setBlock(treasury,Blocks.CHEST.defaultBlockState(),3),"new treasury placed successfully");
  GroundWorks.paintBoundary(l,t);
  ok(l.getBlockState(treasury).is(Blocks.CHEST),"boundary painting leaves cash inventory intact");
 }
 static void oldTreasuryProtected(){
  Tower old=tower();old.receptionStyle=2;old.receptionBuilt=true;
  ServerLevel l=terrain(old);
  BlockPos chest=new BlockPos(old.core.x(),old.core.y()+1,old.core.z());
  l.setBlock(chest,Blocks.CHEST.defaultBlockState(),3);
  var change=GroundWorks.planSite(l,old,old.core.x(),old.core.x(),null);
  ok(change.stream().noneMatch(e->e.pos().equals(chest)),"legacy chest is not a replaceable Y1 air cell");
  GroundWorks.apply(l,change);
  ok(l.getBlockState(chest).is(Blocks.CHEST),"legacy actual chest and money are preserved");
 }
 public static void main(String[] args){deployedCoreRemoved();oldTreasuryProtected();System.out.println("PASS "+n+" R7.54 REAL GroundWorks, provisional-core removal, recessed/legacy chest safety");}
}
