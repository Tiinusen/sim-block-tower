package com.simblocktower.minecraft;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/** Compiles and exercises the actual Minecraft world placement adapter using
 * our isolated physical-world stub instead of only string-matching source. */
public final class MarkerSiteGuardWorldTest {
    private static int checks;
    private static void ok(boolean yes,String message){checks++;if(!yes)throw new AssertionError(message);}
    public static void main(String[] args){
        ServerLevel world=new ServerLevel();
        BlockPos placed=new BlockPos(2,70,2),open=new BlockPos(3,70,2);
        world.setBlock(placed,Blocks.STONE.defaultBlockState(),3);
        ok(MarkerSiteGuard.availableAfterPlacement(world,placed,placed),
            "the freshly placed source marker can remain at its own block");
        ok(MarkerSiteGuard.isVacant(world,open),"ordinary empty destination is vacant");
        ok(MarkerSiteGuard.availableAfterPlacement(world,open,placed),
            "reusable marker may relocate to supported empty cell");
        world.setBlock(open,Blocks.STONE.defaultBlockState(),3);
        ok(!MarkerSiteGuard.isVacant(world,open),"solid physical block is not vacant");
        ok(!MarkerSiteGuard.availableAfterPlacement(world,open,placed),
            "never overwrite another block with the snapped marker");
        world.loaded=false;
        ok(!MarkerSiteGuard.isVacant(world,new BlockPos(4,70,2)),
            "an unloaded destination is not safe");
        world.loaded=true;
        ok(!MarkerSiteGuard.isVacant(world,new BlockPos(4,4000,2)),
            "an out-of-world destination cannot be accepted");
        System.out.println("PASS "+checks+" physical marker world-adapter checks");
    }
}
