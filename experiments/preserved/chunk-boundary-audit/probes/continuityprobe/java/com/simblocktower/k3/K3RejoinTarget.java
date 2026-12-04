package com.simblocktower.k3;

import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.neoforge.NeoForgeCellPort;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import java.util.*;

/** A bounded target witness across an actual physical unload/rejoin. The caller arranges the
 * independent vanilla fixture and player movement. No forced loading, no fixture repair and no
 * readback from a lifecycle callback. First raw readback may precede the ordinary generation-fence
 * release; it is deliberately not a domain qualification or materialization receipt. */
public final class K3RejoinTarget implements AutoCloseable {
    public record Outcome(RejoinMutationTrace.Verdict verdict,int absentPosts,String initial,String actual,List<RejoinMutationTrace.Row> rows){}
    private final ServerLevel level;private final NeoForgeCellPort port;private final CellKey cell;private final BlockPos pos;
    private final RejoinMutationTrace trace;private final LevelChunkTraceBridge bridge;private final String initial;private final int minimumAbsence;
    private int absentPosts;private boolean sawAbsence;private volatile boolean closed;
    public K3RejoinTarget(ServerLevel level,NeoForgeCellPort port,CellKey cell,long normalPost,int minimumAbsence){
        this.level=Objects.requireNonNull(level);this.port=Objects.requireNonNull(port);this.cell=Objects.requireNonNull(cell);
        if(!cell.dimension().equals("minecraft:overworld")||minimumAbsence<1||normalPost<0)throw new IllegalArgumentException("target scope");this.minimumAbsence=minimumAbsence;pos=new BlockPos(cell.x(),cell.y(),cell.z());
        var chunk=level.getChunkSource().getChunkNow(cell.x()>>4,cell.z()>>4);
        if(chunk==null||!level.isPositionEntityTicking(pos))throw new IllegalStateException("fresh live target required");
        initial=chunk.getBlockState(pos).toString();trace=new RejoinMutationTrace(initial,512);trace.post(normalPost);bridge=new LevelChunkTraceBridge(level,pos,trace);
    }
    public void signal(ServerLevel from,int x,int z,boolean load){if(!closed)bridge.signal(from,x,z,load);}
    public Optional<Outcome> post(long normalPost){
        if(closed)throw new IllegalStateException("closed target");trace.post(normalPost);
        if(port.actuallyAbsent(cell)){if(!sawAbsence){sawAbsence=true;trace.absent();}absentPosts++;return Optional.empty();}
        var chunk=level.getChunkSource().getChunkNow(cell.x()>>4,cell.z()>>4);
        if(!sawAbsence)return Optional.empty();
        // Missing raw presence after actual absence is ambiguous, not a clean extended interval.
        if(chunk==null){trace.taint();return Optional.empty();}
        if(absentPosts<minimumAbsence)trace.taint();String actual=chunk.getBlockState(pos).toString();var verdict=trace.finish(actual);var outcome=new Outcome(verdict,absentPosts,initial,actual,trace.rows());close();return Optional.of(outcome);
    }
    @Override public void close(){if(!closed){bridge.close();closed=true;}}
}
