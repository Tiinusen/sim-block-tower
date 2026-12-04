package com.simblocktower.k3;

import com.simblocktower.neoforge.RoomMaterializationBarrier;
import static com.simblocktower.neoforge.RoomMaterializationBarrier.Channel.*;
import static com.simblocktower.neoforge.RoomMaterializationBarrier.NativeEvidence.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;
import net.neoforged.neoforge.event.level.PistonEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import java.util.*;

/** Candidate native source admission. No synthetic source-closure flag: these handlers
 * actually intervene before supported effects. LevelChunk HEAD independently detects escapes.
 * Not a guarantee of other paths, BE, bodies or packet exposure. */
public final class NativeMaterializationHooks {
    @SubscribeEvent public void sent(ChunkWatchEvent.Sent e){RoomMaterializationBarrier.sentChunk(e.getChunk());}
    @SubscribeEvent public void breaking(BreakBlockEvent e){var g=RoomMaterializationBarrier.forLevel(e.getLevel());if(g!=null&&g.denies(e.getPos(),PLAYER_BREAK))e.setCanceled(true);}
    @SubscribeEvent public void use(PlayerInteractEvent.RightClickBlock e){var g=RoomMaterializationBarrier.forLevel(e.getLevel());if(g==null)return;
        var p=e.getPos();var face=e.getFace();var affected=new ArrayList<BlockPos>();affected.add(p);
        if(face!=null){var adjacent=p.relative(face);affected.add(adjacent);for(var d:Direction.values())affected.add(adjacent.relative(d));}
        if(g.deniesAny(affected,PLAYER_USE))e.setCanceled(true);
    }
    /** Native fluid tick can be rescheduled as a whole; never cancel a late block write
     * after it has dropped or destroyed another block. Other fluid routes remain tripwired. */
    public static boolean deferFluidTick(ServerLevel level,BlockPos p){var g=RoomMaterializationBarrier.forLevel(level);if(g==null)return false;
        if(g.denies(p,FLUID_SPREAD))return true;for(var d:Direction.values())if(g.denies(p.relative(d),FLUID_SPREAD))return true;return false;}
    @SubscribeEvent public void falling(EntityTickEvent.Pre e){if(!(e.getEntity() instanceof FallingBlockEntity f))return;var g=RoomMaterializationBarrier.forLevel(f.level());if(g==null)return;
        var b=f.getBoundingBox();var d=f.getDeltaMovement();
        // Conservative swept entity box, including ordinary gravity and a one-cell landing margin.
        if(g.deniesBox(b.minX+Math.min(0,d.x)-1,b.minY+Math.min(0,d.y)-1,b.minZ+Math.min(0,d.z)-1,b.maxX+Math.max(0,d.x)+1,b.maxY+Math.max(0,d.y)+1,b.maxZ+Math.max(0,d.z)+1,FALLING_ENTITY))e.setCanceled(true);
    }
    @SubscribeEvent public void piston(PistonEvent.Pre e){if(!(e.getLevel() instanceof ServerLevel level))return;var g=RoomMaterializationBarrier.forLevel(level);var p=e.getPos();if(g==null||!g.near(p,14))return;
        if(g.deniesAny(List.of(p,e.getFaceOffsetPos()),PISTON)){e.setCanceled(true);return;}
        // Vanilla's push depth is bounded. Do not trigger loads for a speculative resolver.
        if(!neighborhoodPresent(level,p)){if(g.deniesNear(p,14,PISTON))e.setCanceled(true);return;}
        var helper=e.getStructureHelper();if(helper==null){if(g.deniesNear(p,14,PISTON))e.setCanceled(true);return;}
        if(!helper.resolve())return;var affected=new ArrayList<BlockPos>(helper.getToDestroy());
        for(var src:helper.getToPush()){affected.add(src);affected.add(src.relative(helper.getPushDirection()));}
        if(g.deniesAny(affected,PISTON,RESOLVED_PISTON))e.setCanceled(true);
    }
    private static boolean neighborhoodPresent(ServerLevel level,BlockPos p){
        for(int x=(p.getX()-14)>>4;x<=(p.getX()+14)>>4;x++)for(int z=(p.getZ()-14)>>4;z<=(p.getZ()+14)>>4;z++)if(level.getChunkSource().getChunkNow(x,z)==null)return false;return true;
    }
    /** Native affected-block list before block drops/destruction; outside blocks and entity
     * damage remain vanilla. This does not claim blast/body/fire closure beyond this list. */
    @SubscribeEvent public void explosion(ExplosionEvent.Detonate e){var g=RoomMaterializationBarrier.forLevel(e.getLevel());if(g==null||!(e.getLevel() instanceof ServerLevel level))return;
        e.getAffectedBlocks().removeIf(p->{if(!g.covers(p))return false;var chunk=level.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4);
            return g.denies(p,EXPLOSION_BLOCK,chunk!=null&&!chunk.getBlockState(p).isAir()?OCCUPIED_EXPLOSION:null);});}
}
