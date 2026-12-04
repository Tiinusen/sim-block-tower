package com.simblocktower.minecraft;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.Blocks;
/** Physical single-block terrain ascent/descent with disabled vanilla AI. */
public final class TerrainStepWorldTest {
  static int checks;
  static void ok(boolean yes,String why){checks++;if(!yes)throw new AssertionError(why);}
  public static void main(String[] args){
    ServerLevel world=new ServerLevel();
    world.setBlock(new BlockPos(0,64,0),Blocks.SMOOTH_STONE.defaultBlockState(),3);
    world.setBlock(new BlockPos(1,65,0),Blocks.SMOOTH_STONE.defaultBlockState(),3);
    BlockPos low=new BlockPos(0,65,0),high=new BlockPos(1,66,0);
    ok(GuidedWalk.canTerrainStep(world,low,high),"one block ascent with supported headroom");
    ok(GuidedWalk.canTerrainStep(world,high,low),"one block descent with real landing");
    Villager actor=new Villager(world);actor.setNoAi(true);actor.setPos(.5,65,.5);
    for(int tick=0;tick<70;tick++){
      world.gameTime++;
      GuidedWalk.followRoute(world,actor,List.of(low,high),.24);
      if(actor.distanceToSqr(1.5,66,.5)<.01)break;
    }
    ok(actor.distanceToSqr(1.5,66,.5)<.01,"physically reached upper step");
    ok(actor.teleports==0&&actor.moves>1,"moved, not teleported, up terrain");
    ok(!actor.isNoGravity(),"gravity restored after ascent");
    for(int tick=0;tick<70;tick++){
      world.gameTime++;
      GuidedWalk.followRoute(world,actor,List.of(high,low),.24);
      if(actor.distanceToSqr(.5,65,.5)<.01)break;
    }
    ok(actor.distanceToSqr(.5,65,.5)<.01,"physically reached lower step");
    ok(actor.teleports==0&&!actor.isNoGravity(),"descent also preserves physical movement and gravity");
    world.setBlock(new BlockPos(1,66,0),Blocks.STONE_BRICKS.defaultBlockState(),3);
    ok(!GuidedWalk.canTerrainStep(world,low,high),"no step into occupied body cell");
    System.out.println("PASS "+checks+" collision-checked one-block ascent and descent assertions");
  }
}
