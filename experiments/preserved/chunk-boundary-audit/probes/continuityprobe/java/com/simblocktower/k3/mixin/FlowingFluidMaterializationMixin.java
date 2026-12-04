package com.simblocktower.k3.mixin;

import com.simblocktower.k3.NativeMaterializationHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Candidate exact 26.3 scheduled fluid entry. Defer the whole tick before its effects;
 * native tick queue remains the only owner of the deferred vanilla input. */
@Mixin(FlowingFluid.class)
public abstract class FlowingFluidMaterializationMixin {
    @Inject(method="tick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/FluidState;)V",at=@At("HEAD"),cancellable=true,require=1)
    private void sbt$defer(ServerLevel level,BlockPos pos,BlockState block,FluidState fluid,CallbackInfo ci){
        if(NativeMaterializationHooks.deferFluidTick(level,pos)){level.scheduleTick(pos,fluid.getType(),1);ci.cancel();}
    }
}
