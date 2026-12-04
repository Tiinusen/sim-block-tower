package com.simblocktower.minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
/** Real GuidedWalk code on simulated server blocks, not mocked decisions. */
public final class GateNavigationWorldTest {
 public static void main(String[] args){
  ServerLevel l=new ServerLevel();
  for(int z=0;z<7;z++)l.setBlock(new BlockPos(0,64,z),Blocks.SMOOTH_STONE.defaultBlockState(),3);
  BlockPos gate=new BlockPos(0,65,2);
  l.setBlock(gate,Blocks.SPRUCE_FENCE_GATE.defaultBlockState().setValue(BlockStateProperties.OPEN,false),3);
  if(!GuidedWalk.supportedForRoute(l,gate))throw new AssertionError("closed spruce gate must be routable to tower staff");
  Villager npc=new Villager(l);npc.setPos(.5,65,.5);
  for(int i=0;i<65;i++)GuidedWalk.step(l,npc,.5,65,5.5,.18);
  if(npc.getZ()<4.4)throw new AssertionError("staff stuck on closed gate: "+npc.getZ());
  if(Boolean.TRUE.equals(l.getBlockState(gate).getValue(BlockStateProperties.OPEN)))
      throw new AssertionError("worker left gate open after physical crossing");
  if(npc.teleports>0)throw new AssertionError("gate crossing teleported staff");
  BlockPos door=new BlockPos(0,65,3);
  l.setBlock(door,Blocks.OAK_DOOR.defaultBlockState().setValue(BlockStateProperties.OPEN,false),3);
  if(!GuidedWalk.supportedForRoute(l,door))throw new AssertionError("closed wood door must be traversable");
  // A second person must also be able to OPEN and CLOSE an ordinary wooden
  // door (iron/elevator doors remain strictly protected by shaft logic).
  l.setBlock(gate,Blocks.AIR.defaultBlockState(),3);
  Villager resident=new Villager(l);resident.setPos(.5,65,.5);
  for(int i=0;i<65;i++)GuidedWalk.step(l,resident,.5,65,5.5,.18);
  if(resident.getZ()<4.4||resident.teleports>0)
      throw new AssertionError("resident was unable to walk through a closed wooden door");
  if(Boolean.TRUE.equals(l.getBlockState(door).getValue(BlockStateProperties.OPEN)))
      throw new AssertionError("resident left door open after exiting");
  if(GuidedWalk.supportedForRoute(l,new BlockPos(0,65,12)))throw new AssertionError("unsupported air is not a path");
  System.out.println("PASS shared NPC gate and wooden door opening/closing, physical crossings without teleport");
 }
}
