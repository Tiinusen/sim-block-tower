package com.simblocktower.k3;

import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.neoforge.NeoForgeCellPort;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import java.util.*;
import static com.simblocktower.k3.IndependentBatch.*;

/** A falsification probe, not a certificate. Both isolated columns receive the same explicit
 * delayed vanilla sand tick and support removal. Only the reference remains entity-ticking.
 * If the reference falls while the absent target has no observed storage write, write-only
 * monitoring cannot establish the reference's physical history. Never set the target result. */
final class K3DeferredTickCase implements Fixture {
    @FunctionalInterface interface Move {void to(int x,int y,int z);}
    private static final int DELAY=600,SETTLE=20;
    private enum Stage { B_READY,B_SETTLE,B_WAIT,A_RETURN }
    private final ServerLevel level;private final NeoForgeCellPort port;private final BlockPos a,b;private final Move move;
    private final List<String> rows=new ArrayList<>();private LevelChunkTraceBridge bridge;private RejoinMutationTrace trace;
    private MutationEpoch targetEpoch;private MutationEpoch.Mark baseline;private Stage stage;private int age,absentPosts;private long post,aTrigger,bTrigger;private boolean sawAbsence,readFirst;
    K3DeferredTickCase(ServerLevel level,NeoForgeCellPort port,int x,int y,int z,int remoteX,Move move){this.level=level;this.port=port;this.move=move;a=new BlockPos(x,y,z);b=new BlockPos(remoteX,y,z);}
    public String id(){return "DEFERRED_VANILLA_TICK";}
    private static BlockPos above(BlockPos p,int dy){return new BlockPos(p.getX(),p.getY()+dy,p.getZ());}
    private static CellKey cell(BlockPos p){return new CellKey("minecraft:overworld",p.getX(),p.getY(),p.getZ());}
    private boolean readable(BlockPos p){return level.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4)!=null&&level.isPositionEntityTicking(p);}
    private boolean available(BlockPos p){if(!readable(p)||!level.isInWorldBounds(above(p,6)))return false;for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)if(level.getChunkSource().getChunkNow((p.getX()>>4)+dx,(p.getZ()>>4)+dz)==null)return false;return true;}
    private BlockState read(BlockPos p){if(!readable(p))throw new IllegalStateException("fixture unavailable "+p);return level.getBlockState(p);}
    private void set(BlockPos p,BlockState s){if(!available(p))throw new IllegalStateException("fixture write would exceed current world");if(!read(p).equals(s)&&!level.setBlock(p,s,3))throw new IllegalStateException("fixture edit refused");}
    private void setupColumn(BlockPos p){for(int dy=-1;dy<=6;dy++)if(!read(above(p,dy)).is(Blocks.AIR))throw new IllegalStateException("column not fresh");set(above(p,-1),Blocks.STONE_BRICKS.defaultBlockState());set(above(p,5),Blocks.STONE_BRICKS.defaultBlockState());set(above(p,6),Blocks.SAND.defaultBlockState());}
    private void trigger(BlockPos p){var source=above(p,6);if(level.getBlockTicks().hasScheduledTick(source,Blocks.SAND))throw new IllegalStateException("initial vanilla tick not drained");if(!read(source).is(Blocks.SAND)||!read(p).is(Blocks.AIR))throw new IllegalStateException("invalid trigger baseline");
        level.scheduleTick(source,Blocks.SAND,DELAY);if(!level.getBlockTicks().hasScheduledTick(source,Blocks.SAND))throw new IllegalStateException("delayed vanilla tick not observed");set(above(p,5),Blocks.AIR.defaultBlockState());
        if(!level.getBlockTicks().hasScheduledTick(source,Blocks.SAND)||!read(p).is(Blocks.AIR))throw new IllegalStateException("pending-input baseline lost");}
    public boolean ready(){return available(a);}
    public void setup(){setupColumn(a);}
    public void begin(long normalPost){post=normalPost;trigger(a);aTrigger=post;var chunk=level.getChunkSource().getChunkNow(a.getX()>>4,a.getZ()>>4);var palette=chunk.getSection(chunk.getSectionIndex(a.getY())).getStates();
        if(!((Object)palette instanceof PaletteObservationAccess access))throw new IllegalStateException("palette hook absent");targetEpoch=access.sbt$observeCell(Thread.currentThread(),a.getX()&15,a.getY()&15,a.getZ()&15);baseline=targetEpoch.mark();
        trace=new RejoinMutationTrace(read(a).toString(),512);trace.post(post);bridge=new LevelChunkTraceBridge(level,a,trace);
        rows.add("A actual delayed tick queued; target initial air; delay="+DELAY+"; post="+post+"; mark="+baseline);move.to(b.getX()-5,b.getY(),b.getZ()-3);stage=Stage.B_READY;age=0;}
    public void signal(ServerLevel from,int x,int z,boolean load){var value=bridge;if(value!=null)value.signal(from,x,z,load);}
    public Optional<Outcome> poll(long normalPost){post=normalPost;trace.post(post);age++;
        if(port.actuallyAbsent(cell(a))){if(!sawAbsence){sawAbsence=true;trace.absent();}absentPosts++;}
        else if(stage!=Stage.A_RETURN){if(sawAbsence)return result(Status.INCONCLUSIVE,"A reloaded unexpectedly before reference");if(!targetEpoch.mark().equals(baseline))return result(Status.INCONCLUSIVE,"A target mutated before absence");}
        return switch(stage){
            case B_READY->{if(available(b)){setupColumn(b);stage=Stage.B_SETTLE;age=0;}yield Optional.empty();}
            case B_SETTLE->{if(age>=SETTLE){trigger(b);bTrigger=post;rows.add("B same delayed tick queued; post="+post);stage=Stage.B_WAIT;age=0;}yield Optional.empty();}
            case B_WAIT->reference();
            case A_RETURN->returning();
        };}
    private Optional<Outcome> reference(){if(!readable(b))return result(Status.INCONCLUSIVE,"loaded reference became unavailable");if(!read(b).is(Blocks.SAND))return Optional.empty();
        rows.add("B actual sand at target; elapsed="+(post-bTrigger)+"; A absentPosts="+absentPosts+"; A target epoch="+targetEpoch.mark());
        if(post-bTrigger<DELAY||post-aTrigger<DELAY||absentPosts<80||!port.actuallyAbsent(cell(a))||!targetEpoch.mark().equals(baseline)||!trace.complete())return result(Status.INCONCLUSIVE,"reference effect did not establish clean absent interval after delayed due");
        // Observe first raw rejoin independently, then wait for the real vanilla effect.
        move.to(a.getX()-5,a.getY(),a.getZ()-3);stage=Stage.A_RETURN;age=0;return Optional.empty();}
    private Optional<Outcome> returning(){var c=level.getChunkSource().getChunkNow(a.getX()>>4,a.getZ()>>4);if(c==null)return Optional.empty();if(!readFirst){readFirst=true;rows.add("A first raw rejoin state="+c.getBlockState(a)+"; post="+post);}
        if(!readable(a)||!read(a).is(Blocks.SAND))return Optional.empty();var actual=read(a).toString();var verdict=trace.finish(actual);rows.add("A actual delayed sand after return; verdict="+verdict+"; post="+post);
        if(verdict!=RejoinMutationTrace.Verdict.WRITE_BEFORE_READBACK)return result(Status.FAIL,"real delayed effect without complete ordered witness");
        return result(Status.PASS,"FALSIFIER: same scheduled input; B target changed while A actually absent with unchanged target epoch; A changed only after rejoin; observation alone is not V authority");}
    private Optional<Outcome> result(Status s,String detail){return Optional.of(new Outcome(id(),s,detail,diagnostics()));}
    public List<String> diagnostics(){var out=new ArrayList<>(rows);if(trace!=null)trace.rows().forEach(r->out.add(r.toString()));return List.copyOf(out);}
    public void close(){if(bridge!=null){bridge.close();bridge=null;}}
}
