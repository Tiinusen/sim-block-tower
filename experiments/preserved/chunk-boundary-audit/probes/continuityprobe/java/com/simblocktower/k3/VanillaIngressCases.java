package com.simblocktower.k3;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import java.util.*;
import java.util.function.Predicate;

/** K3 physical batch component, disposable fixture only. Source candidate, not installed or run.
 * Trigger edits are outside the target palette; completion must be independently read from the
 * actual vanilla result block. An epoch change alone is never PASS. No forced chunks or product
 * writes. Caller owns placement, timeout handling, safe isolation, normal Posts and export. */
public final class VanillaIngressCases {
    public enum Result { RUNNING, PASS_OBSERVED_PATH, FAIL_MISSED_MUTATION, INCONCLUSIVE_NO_EFFECT, NOT_RUN_UNAVAILABLE }
    public record Edit(BlockPos pos,BlockState state){}
    public record Case(String id,BlockPos target,BlockState initial,List<Edit> setup,List<Edit> trigger,Predicate<BlockState> effect,int timeout){
        public Case{
            setup=List.copyOf(setup);trigger=List.copyOf(trigger);if(timeout<1||trigger.isEmpty())throw new IllegalArgumentException("fixture shape");
            if(trigger.stream().anyMatch(e->samePalette(target,e.pos())))throw new IllegalArgumentException("trigger would contaminate target mutation witness");
            if(effect.test(initial))throw new IllegalArgumentException("effect already true initially");
        }
        private static boolean samePalette(BlockPos a,BlockPos b){return a.getX()>>4==b.getX()>>4&&a.getY()>>4==b.getY()>>4&&a.getZ()>>4==b.getZ()>>4;}
    }
    public record Outcome(String id,Result result,String initial,String actual,MutationEpoch.Mark before,MutationEpoch.Mark after,int posts){}
    private final ServerLevel level;private final Thread owner=Thread.currentThread();
    private Case active;private MutationEpoch clock;private MutationEpoch.Mark before;private int posts;
    public VanillaIngressCases(ServerLevel level){this.level=Objects.requireNonNull(level);}
    public static List<Case> fixtures(int boundaryX,int paletteBaseY,int z){
        if((boundaryX&15)!=0||(paletteBaseY&15)!=0)throw new IllegalArgumentException("must cross palette boundary");
        int y=paletteBaseY+13;return List.of(gravity(boundaryX-1,y,z),fluid(boundaryX,y,z+32),piston(boundaryX,y,z+64),explosion(boundaryX,y,z+96));
    }
    private static Case gravity(int x,int y,int z){var t=pos(x,y,z);return new Case("GRAVITY",t,air(),List.of(edit(x,y-1,z,stone())),List.of(edit(x,y+4,z,Blocks.SAND.defaultBlockState())),s->s.is(Blocks.SAND),240);}
    private static Case fluid(int x,int y,int z){var t=pos(x-1,y,z);var setup=new ArrayList<Edit>();for(int dx=-2;dx<=2;dx++)for(int dz=-1;dz<=1;dz++)setup.add(edit(x+dx,y-1,z+dz,stone()));
        // Channel source in adjacent chunk; support and walls ensure horizontal ingress.
        for(int dx=-2;dx<=2;dx++){setup.add(edit(x+dx,y,z-1,stone()));setup.add(edit(x+dx,y,z+1,stone()));}
        setup.add(edit(x+1,y,z,stone()));setup.add(edit(x-2,y,z,stone()));
        return new Case("FLUID",t,air(),setup,List.of(edit(x,y,z,Blocks.WATER.defaultBlockState())),s->s.is(Blocks.WATER),240);
    }
    private static Case piston(int x,int y,int z){var t=pos(x-2,y,z);return new Case("PISTON",t,air(),List.of(edit(x-1,y,z,stone()),edit(x,y,z,Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING,Direction.WEST))),List.of(edit(x+1,y,z,Blocks.REDSTONE_BLOCK.defaultBlockState())),s->s.is(Blocks.STONE_BRICKS),240);}
    private static Case explosion(int x,int y,int z){var t=pos(x-1,y,z);var wood=Blocks.OAK_PLANKS.defaultBlockState();return new Case("EXPLOSION",t,wood,List.of(new Edit(t,wood),edit(x,y-1,z,stone()),edit(x,y,z,Blocks.TNT.defaultBlockState())),List.of(edit(x+1,y,z,Blocks.REDSTONE_BLOCK.defaultBlockState())),s->s.is(Blocks.AIR),300);}
    private static BlockPos pos(int x,int y,int z){return new BlockPos(x,y,z);}
    private static Edit edit(int x,int y,int z,BlockState state){return new Edit(pos(x,y,z),state);}
    private static BlockState air(){return Blocks.AIR.defaultBlockState();}
    private static BlockState stone(){return Blocks.STONE_BRICKS.defaultBlockState();}
    private void owner(){if(Thread.currentThread()!=owner)throw new IllegalStateException("owner only");}
    private boolean readable(BlockPos p){return level.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4)!=null&&level.isPositionEntityTicking(p);}
    private BlockState read(BlockPos p){if(!readable(p))throw new IllegalStateException("fixture chunk unavailable "+p);return level.getBlockState(p);}
    private void write(Edit e){if(!readable(e.pos())||!level.isInWorldBounds(e.pos()))throw new IllegalStateException("fixture write would exceed current world");if(!read(e.pos()).equals(e.state())&&!level.setBlock(e.pos(),e.state(),3))throw new IllegalStateException("fixture write refused");}
    /** Fixture readiness only. Check neighboring chunk data before any normal vanilla edits. */
    public boolean available(Case c){owner();var cells=new HashSet<BlockPos>();cells.add(c.target());c.setup().forEach(e->cells.add(e.pos()));c.trigger().forEach(e->cells.add(e.pos()));
        for(var p:cells){if(!readable(p)||!level.isInWorldBounds(p))return false;for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)if(level.getChunkSource().getChunkNow((p.getX()>>4)+dx,(p.getZ()>>4)+dz)==null)return false;}return true;
    }
    /** Setup only; caller waits normal Posts, then calls begin. A failed setup must be reported independently. */
    public void setup(Case c){owner();if(active!=null)throw new IllegalStateException("active fixture");if(!available(c))throw new IllegalStateException("fixture surroundings unavailable");
        var all=new ArrayList<>(c.setup());all.addAll(c.trigger());for(var e:all)if(!read(e.pos()).is(Blocks.AIR))throw new IllegalStateException("fixture not fresh "+e.pos());
        if(!read(c.target()).is(Blocks.AIR))throw new IllegalStateException("target not fresh");for(var e:c.setup())write(e);
    }
    /** Only safe actual live section, before separate trigger; no room qualification or cert is created. */
    public void begin(Case c){owner();if(active!=null)throw new IllegalStateException("active fixture");if(!available(c))throw new IllegalStateException("fixture surroundings unavailable before trigger");
        var p=c.target();if(!read(p).equals(c.initial()))throw new IllegalStateException("initial target changed");
        var chunk=level.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4);if(chunk==null)throw new IllegalStateException("missing target chunk");
        var states=chunk.getSection(chunk.getSectionIndex(p.getY())).getStates();if(!((Object)states instanceof PaletteObservationAccess access))throw new IllegalStateException("palette mixin not applied");
        clock=access.sbt$observeCell(owner,p.getX()&15,p.getY()&15,p.getZ()&15);before=clock.mark();if(!before.quiescent())throw new IllegalStateException("dirty baseline");
        active=c;posts=0;for(var e:c.trigger())write(e);
    }
    public Outcome post(){owner();if(active==null)throw new IllegalStateException("no active fixture");posts++;
        if(!readable(active.target()))return finish(Result.NOT_RUN_UNAVAILABLE,"unavailable");var actual=read(active.target());
        var p=active.target();var chunk=level.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4);
        if(chunk==null||!((Object)chunk.getSection(chunk.getSectionIndex(p.getY())).getStates() instanceof PaletteObservationAccess access)||access.sbt$observeCell(owner,p.getX()&15,p.getY()&15,p.getZ()&15)!=clock)return finish(Result.NOT_RUN_UNAVAILABLE,"target palette replaced");
        var after=clock.mark();
        if(active.effect().test(actual))return finish(!before.equals(after)&&after.quiescent()?Result.PASS_OBSERVED_PATH:Result.FAIL_MISSED_MUTATION,actual.toString());
        if(posts>=active.timeout())return finish(Result.INCONCLUSIVE_NO_EFFECT,actual.toString());
        return new Outcome(active.id(),Result.RUNNING,active.initial().toString(),actual.toString(),before,after,posts);
    }
    private Outcome finish(Result result,String actual){var value=new Outcome(active.id(),result,active.initial().toString(),actual,before,clock.mark(),posts);active=null;clock=null;before=null;return value;}
    public void abandon(){owner();active=null;clock=null;before=null;}
}
