package com.simblocktower.minecraft;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;

/** Only called for verified, protected lift travel/dock cells. Winter weather
 * can deposit a thin SNOW layer in an unfinished/open shaft. It must not turn
 * into a permanent fleet emergency; full snow blocks, powder snow, fluids,
 * foreign building blocks and block entities remain forbidden. */
final class ShaftWeatherSnow {
    private ShaftWeatherSnow() {}
    static boolean clearLayer(ServerLevel level,BlockPos at){
        if(!level.isInWorldBounds(at)||!level.hasChunkAt(at))return false;
        if(!level.getBlockState(at).is(Blocks.SNOW)
            ||!level.getFluidState(at).isEmpty()||level.getBlockEntity(at)!=null)return false;
        return level.setBlock(at,Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL)
            &&level.getBlockState(at).isAir();
    }
}
