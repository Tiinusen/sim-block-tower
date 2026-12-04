package com.simblocktower.minecraft;

import com.simblocktower.core.Geometry;
import com.simblocktower.core.LobbyEntrance;
import com.simblocktower.core.RoomTemplate.Material;
import com.simblocktower.core.TowerWorld.Tower;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Server-side landscaping for explicitly claimed land. Preflight runs BEFORE any coin consumption.
 *  Lobby floor replaces topsoil at the natural ground level (flush with surrounding grass); holes/caves directly underneath are filled to first solid
 *  within MAX_FOUNDATION_DEPTH, using dirt. Glass / tower constructs remain separate.
 */
public final class GroundWorks {
    private GroundWorks() {}
    public static final int MAX_FOUNDATION_DEPTH=48;
    private static final Block YELLOW=Blocks.CONCRETE.pick(DyeColor.YELLOW);
    private static final Block BLACK=Blocks.CONCRETE.pick(DyeColor.BLACK);
    private static final BlockState STONE=Blocks.SMOOTH_STONE.defaultBlockState();
    private static final BlockState DIRT=Blocks.DIRT.defaultBlockState();
    public record Change(BlockPos pos, BlockState before, BlockState after) {}

    /** A complete preflight plan for newly acquired X columns. May throw but never edits the world. */
    public static List<Change> planSite(ServerLevel level,Tower tower,int fromX,int toX){
        return planSite(level,tower,fromX,toX,null);
    }
    /** The undeployed core is the ONLY provisional core that may be cleared during deployment. */
    public static List<Change> planSite(ServerLevel level,Tower tower,int fromX,int toX,BlockPos relocatingCore){
        if(fromX>toX||toX-fromX>32)throw new IllegalArgumentException("site too large");
        int y=tower.core.y();
        LinkedHashMap<BlockPos,Change> plan=new LinkedHashMap<>();
        for(int x=fromX;x<=toX;x++)for(int z=tower.frontZ();z<tower.frontZ()+Geometry.DEPTH;z++){
            // No paid or starting site can silently erase a tower core, deployed or not.
            for(int dy=0;dy<=4;dy++){
                BlockPos scanned=new BlockPos(x,y+dy,z);
                ensureLoaded(level,scanned);
                if(level.getBlockState(scanned).is(SimBlockTowerMod.TOWER_CORE.get())
                    && !scanned.equals(relocatingCore))
                    throw new IllegalStateException("Another Tower Core blocks the site at "+scanned.toShortString());
            }
            // Backfill only unsupported void/fluid UNDER the surface-aligned lobby, not existing solid terrain.
            boolean supported=false;
            for(int step=1;step<=MAX_FOUNDATION_DEPTH;step++){
                BlockPos b=new BlockPos(x,y-step,z);
                ensureLoaded(level,b);
                BlockState state=level.getBlockState(b);
                if(!state.isAir()&&!state.canBeReplaced()&&level.getFluidState(b).isEmpty()){
                    supported=true;break;
                }
                queue(level,plan,b,DIRT);
            }
            if(!supported)throw new IllegalStateException("No solid foundation within "+MAX_FOUNDATION_DEPTH+" blocks at X="+x+", Z="+z);
            BlockPos floor=new BlockPos(x,y,z);
            if(!floor.equals(MinecraftWorldView.bp(tower.core)))queue(level,plan,floor,STONE);
            for(int dy=1;dy<=4;dy++){
                BlockPos free=new BlockPos(x,y+dy,z);
                // During a NEW deploy, the selected undeployed Core is an
                // explicit relocation target and must be removed from the
                // Y1 air volume. On later land purchases, preserve the
                // original above-core treasury/legacy block untouched.
                if(relocatingCore==null&&free.equals(MinecraftWorldView.bp(tower.core).above()))continue;
                BlockState desired=Blocks.AIR.defaultBlockState();
                // Entrance arches are owned by the new reception builder's
                // durable plan. No instant arch during first deployment.
                // Old towers are never passed through this deployment path.
                queue(level,plan,free,desired);
            }
            // Land ownership extends vertically. A spruce crown left at Y+12
            // otherwise blocks upper floors even after the lobby is cleared.
            // Never delete buildings or containers above Y+4. Only natural
            // log/leaf blocks are eligible, in already-loaded purchased columns.
            int maxY=Math.min(y+tower.maxFloors*Geometry.FLOOR_PITCH+4,y+350);
            for(int height=y+5;height<maxY;height++){
                BlockPos crown=new BlockPos(x,height,z);
                if(!level.isInWorldBounds(crown))break;
                ensureLoaded(level,crown);
                BlockState state=level.getBlockState(crown);
                if((state.is(BlockTags.LEAVES)||state.is(BlockTags.LOGS))
                    &&level.getBlockEntity(crown)==null)
                    queue(level,plan,crown,Blocks.AIR.defaultBlockState());
            }
        }
        return List.copyOf(plan.values());
    }
    private static void ensureLoaded(ServerLevel level,BlockPos p){
        if(!level.isInWorldBounds(p)||!level.hasChunkAt(p))
            throw new IllegalStateException("Build position outside loaded world at "+p.toShortString()+"; move nearer to the edge");
    }
    private static void queue(ServerLevel level,Map<BlockPos,Change> plan,BlockPos p,BlockState desired){
        ensureLoaded(level,p);
        BlockState old=level.getBlockState(p);
        if(old.equals(desired))return;
        // Temporary room markers survive a paid terrain preparation.

        // Never erase chests, furnaces, signs, spawners or other block-entity data.
        if(level.getBlockEntity(p)!=null)throw new IllegalStateException("Protected inventory or block entity at "+p.toShortString());
        if(old.is(Blocks.BEDROCK))throw new IllegalStateException("Bedrock at "+p.toShortString());
        plan.put(p,new Change(p,old,desired));
    }
    /** All block writes are planned before entry. A runtime failure attempts reverse restoration. */
    public static void apply(ServerLevel level,List<Change> changes){
        ArrayList<Change> done=new ArrayList<>();
        try{
            // Validate the entire snapshot BEFORE writes: removing support may
            // legitimately update snow, flowers or other prepared cells.
            for(Change c:changes)if(!level.getBlockState(c.pos()).equals(c.before()))
                throw new IllegalStateException("Terrain changed during purchase: "+c.pos());
            for(Change c:changes){
                done.add(c);
                if(!level.getBlockState(c.pos()).equals(c.after())&&!level.setBlock(c.pos(),c.after(),Block.UPDATE_CLIENTS))
                    throw new IllegalStateException("Cannot prepare "+c.pos());
            }
            for(Change c:changes)if(!level.getBlockState(c.pos()).equals(c.after()))throw new IllegalStateException("Terrain preparation mismatch: "+c.pos());
        }catch(RuntimeException ex){
            for(int i=done.size()-1;i>=0;i--){Change c=done.get(i);level.setBlock(c.pos(),c.before(),Block.UPDATE_ALL);}
            throw ex;
        }
    }
    /** Restore only a preflighted changed footprint on failed/aborted purchase.
     *  Terrain plans refuse block entities; no player inventories can be silently overwritten.
     */
    public static void restore(ServerLevel level,List<Change> changes){
        for(int i=changes.size()-1;i>=0;i--){
            Change c=changes.get(i);
            if(!level.setBlock(c.pos(),c.before(),Block.UPDATE_ALL))
                throw new IllegalStateException("Could not roll back prepared land at "+c.pos());
        }
    }
    public static boolean isMarker(BlockState state){return state.is(YELLOW)||state.is(BLACK);}
    /** Paint actual yellow/black concrete floor cubes on the currently purchased perimeter.
     *  Never changes non-floor blocks. Call after creating / purchasing / preparing land.
     */
    public static void paintBoundary(ServerLevel level,Tower t){
        int y=t.core.y(),z0=t.frontZ(),z1=z0+Geometry.DEPTH-1;
        for(int x=t.minX;x<=t.maxX;x++)for(int z=z0;z<=z1;z++){
            BlockPos p=new BlockPos(x,y,z);
            if(p.equals(MinecraftWorldView.bp(t.core))||!level.hasChunkAt(p))continue;
            BlockState current=level.getBlockState(p);
            if(!current.is(Blocks.SMOOTH_STONE)&&!isMarker(current))continue;
            // Only the two lengthwise X boundaries are striped. Front and rear are plain stone.
            boolean edge=x==t.minX||x==t.maxX;
            BlockState target=edge?((z&1)==0?YELLOW:BLACK).defaultBlockState():STONE;
            if(!current.equals(target))level.setBlock(p,target,Block.UPDATE_ALL);
        }
    }
}
