package com.simblocktower.minecraft;

import com.simblocktower.core.MarkerSitePolicy;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Server-only adapter for the legacy reusable physical Shell marker.
 * Do not put NeoForge/BlockState details in the pure construction domain. */
final class MarkerSiteGuard {
    private MarkerSiteGuard(){}

    static boolean isVacant(ServerLevel level,BlockPos at){
        return level.isInWorldBounds(at)&&level.hasChunkAt(at)
            &&level.getBlockState(at).isAir()
            &&level.getBlockEntity(at)==null&&level.getFluidState(at).isEmpty();
    }

    static boolean availableAfterPlacement(ServerLevel level,BlockPos destination,BlockPos source){
        // The source has already become our Shell Block in EntityPlaceEvent.
        // Do NOT incorrectly require it to be air if snapping stayed put.
        return MarkerSitePolicy.mayUse(source,destination,p->isVacant(level,p));
    }
}
