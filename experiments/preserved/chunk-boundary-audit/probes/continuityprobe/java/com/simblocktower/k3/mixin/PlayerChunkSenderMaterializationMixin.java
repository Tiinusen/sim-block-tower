package com.simblocktower.k3.mixin;

import com.simblocktower.neoforge.RoomMaterializationBarrier;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.network.PlayerChunkSender;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.*;

/** Candidate native packet-selection barrier, not a server-chunk ticket or client rewrite.
 * Return deferred selections to the existing native pending set; never lose a pending send.
 * A real ChunkWatchEvent.Sent is the independent bypass witness. */
@Mixin(PlayerChunkSender.class)
public abstract class PlayerChunkSenderMaterializationMixin {
    @Inject(method="collectChunksToSend(Lnet/minecraft/server/level/ChunkMap;Lnet/minecraft/world/level/ChunkPos;)Ljava/util/List;",at=@At("RETURN"),cancellable=true,require=1)
    private void sbt$guardSelection(ChunkMap map,ChunkPos playerPos,CallbackInfoReturnable<List<LevelChunk>> ci){
        var result=ci.getReturnValue();ArrayList<LevelChunk> allowed=null;
        for(int i=0;i<result.size();i++){var chunk=result.get(i);
            if(RoomMaterializationBarrier.withholdChunk(chunk)){
                if(allowed==null)allowed=new ArrayList<>(result.subList(0,i));
                ((PlayerChunkSender)(Object)this).markChunkPendingToSend(chunk);
            }else if(allowed!=null)allowed.add(chunk);
        }
        if(allowed!=null)ci.setReturnValue(allowed);
    }
}
