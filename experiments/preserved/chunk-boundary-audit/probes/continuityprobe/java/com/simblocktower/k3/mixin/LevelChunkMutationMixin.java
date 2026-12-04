package com.simblocktower.k3.mixin;

import com.simblocktower.k3.LevelChunkTraceBridge;
import com.simblocktower.neoforge.RoomMaterializationBarrier;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Source-only diagnostic hook. Intentionally no cancellation, state rewrite or access grant.
 * Exact published 26.3 signature; real .103 compilation/application is still NOT_RUN. */
@Mixin(LevelChunk.class)
public abstract class LevelChunkMutationMixin {
    @Inject(method="setBlockState(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Lnet/minecraft/world/level/block/state/BlockState;",at=@At("HEAD"),require=1)
    private void sbt$before(BlockPos pos,BlockState state,int flags,CallbackInfoReturnable<BlockState> ci){RoomMaterializationBarrier.beforeMutation((LevelChunk)(Object)this,pos,state);LevelChunkTraceBridge.before((LevelChunk)(Object)this,pos,state);}
    @Inject(method="setBlockState(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Lnet/minecraft/world/level/block/state/BlockState;",at=@At("RETURN"),require=1)
    private void sbt$after(BlockPos pos,BlockState state,int flags,CallbackInfoReturnable<BlockState> ci){LevelChunkTraceBridge.after((LevelChunk)(Object)this,pos);}
}
