package com.simblocktower.k3;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import java.util.Objects;

/** Disposable physical probe only. Watches one world-coordinate even if its palette object is
 * replaced. No chunk references retained, no force-load, no mutations, no event cancellation.
 * Global hook is inert unless a probe owns an explicit scope; clear at terminal/shutdown. */
public final class LevelChunkTraceBridge implements AutoCloseable {
    private static volatile LevelChunkTraceBridge active;
    private final ServerLevel level;private final BlockPos target;private final RejoinMutationTrace trace;private final Thread owner=Thread.currentThread();
    public LevelChunkTraceBridge(ServerLevel level,BlockPos target,RejoinMutationTrace trace){
        this.level=Objects.requireNonNull(level);this.target=new BlockPos(target.getX(),target.getY(),target.getZ());this.trace=Objects.requireNonNull(trace);
        synchronized(LevelChunkTraceBridge.class){if(active!=null)throw new IllegalStateException("one disposable trace at a time");active=this;}
    }
    private static LevelChunkTraceBridge matching(LevelChunk chunk,BlockPos pos){var a=active;return a!=null&&a.level==chunk.getLevel()&&a.target.equals(pos)?a:null;}
    public static void before(LevelChunk chunk,BlockPos pos,BlockState next){var a=matching(chunk,pos);if(a==null)return;if(Thread.currentThread()!=a.owner){a.trace.taint();return;}
        try{a.trace.begin(chunk.getBlockState(pos).toString(),next.toString());}catch(RuntimeException ex){a.trace.taint();}}
    public static void after(LevelChunk chunk,BlockPos pos){var a=matching(chunk,pos);if(a==null)return;if(Thread.currentThread()!=a.owner){a.trace.taint();return;}
        try{a.trace.end(chunk.getBlockState(pos).toString());}catch(RuntimeException ex){a.trace.taint();}}
    public void signal(ServerLevel from,int x,int z,boolean load){if(from==level&&(target.getX()>>4)==x&&(target.getZ()>>4)==z)trace.signal(load);}
    @Override public void close(){if(Thread.currentThread()!=owner)throw new IllegalStateException("trace owner only");synchronized(LevelChunkTraceBridge.class){if(active==this)active=null;}}
}
