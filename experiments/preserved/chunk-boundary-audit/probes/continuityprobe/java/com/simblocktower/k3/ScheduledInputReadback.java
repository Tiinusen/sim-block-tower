package com.simblocktower.k3;

import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.world.ChunkObservationGate;
import net.minecraft.server.level.ServerLevel;
import java.util.*;

/** Read-only, non-authorizing K3 diagnostic at a normal server Post (after the level tick).
 * Counts the WHOLE declared chunks' block and fluid queues, including saved pending ticks.
 * It neither drains nor schedules ticks and never requests a load. An empty sample is NOT
 * proof of causal closure: collected callbacks, future inputs, other chunks, entities,
 * random ticks, block events and BE state are not certified. No production proof port. */
public final class ScheduledInputReadback {
    public enum Status { EMPTY_QUEUES_AT_POST, PENDING, UNKNOWN }
    public record Sample(Status status,int chunksRead,int unknown,long blockTicks,long fluidTicks) {}
    private static final String DIM="minecraft:overworld";
    private static final int MAX_CHUNKS=64;
    private final ServerLevel level;
    private final Thread owner=Thread.currentThread();
    public ScheduledInputReadback(ServerLevel level){this.level=Objects.requireNonNull(level);}
    public Sample sample(Collection<CellKey> anchors){
        if(Thread.currentThread()!=owner)throw new IllegalStateException("server owner only");
        if(anchors.isEmpty()||anchors.size()>MAX_CHUNKS)throw new IllegalArgumentException("queue observation budget");
        var keys=new HashSet<ChunkObservationGate.Key>();
        for(var c:anchors)if(!DIM.equals(c.dimension())||!keys.add(new ChunkObservationGate.Key(DIM,c.x()>>4,c.z()>>4)))throw new IllegalArgumentException("invalid or duplicate chunk anchor");
        int read=0,unknown=0;long blocks=0,fluids=0;
        for(var key:keys){
            var chunk=level.getChunkSource().getChunkNow(key.x(),key.z());
            if(chunk==null){unknown++;continue;}
            int b=chunk.getBlockTicks().count(),f=chunk.getFluidTicks().count();
            if(b<0||f<0||level.getChunkSource().getChunkNow(key.x(),key.z())!=chunk){unknown++;continue;}
            blocks+=b;fluids+=f;read++;
        }
        Status status=blocks>0||fluids>0?Status.PENDING:unknown>0?Status.UNKNOWN:Status.EMPTY_QUEUES_AT_POST;
        return new Sample(status,read,unknown,blocks,fluids);
    }
}
