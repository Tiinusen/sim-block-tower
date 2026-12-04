package com.simblocktower.a0;

import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** Test cells on natural grass only; never overwrite player/foreign blocks. */
final class A0B2Fixture {
    static final int JOURNAL=0,UNWRITTEN=1,STALE=2,SENTINEL=3,
        CASH_HOPPER=4,CASH_SOURCE=5,CASH_SINK=6,CASH_MANUAL=7,
        BLOCKED_HOPPER=8,BLOCKED_SOURCE=9,BLOCKED_SINK=10,
        ROOM_A=11,ROOM_B=12,CORE_A=13,CORE_B=14;
    private static final int[][] DELTAS={{0,0,0},{1,0,0},{2,0,0},{3,0,0},
        {7,0,0},{7,1,0},{8,0,0},{7,0,4},
        {13,0,0},{13,1,0},{14,0,0},
        {0,0,4},{1,0,4},{0,0,8},{4,0,8}};
    final ServerLevel level;
    final BlockPos base;
    A0B2Fixture(ServerLevel world,BlockPos base){this.level=world;this.base=base;}
    BlockPos at(int cell){return base.offset(DELTAS[cell][0],DELTAS[cell][1],DELTAS[cell][2]);}
    BlockPos npc(){return base.offset(8,0,8);}
    static BlockPos anchor(ServerLevel world,int x,int z){
        int y=world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z)-1;
        if(!world.getBlockState(new BlockPos(x,y,z)).is(Blocks.GRASS_BLOCK))
            throw new IllegalStateException("NOT_NATURAL_SUPERFLAT:"+x+","+y+","+z);
        return new BlockPos(x,y+1,z);
    }
    static BlockState block(int id){return switch(id){
        case JOURNAL,UNWRITTEN->Blocks.AIR.defaultBlockState();
        case STALE,ROOM_A,ROOM_B->Blocks.STONE_BRICKS.defaultBlockState();
        case SENTINEL->Blocks.WOOL.pick(DyeColor.RED).defaultBlockState();
        case CASH_SOURCE,CASH_SINK,CASH_MANUAL,BLOCKED_SOURCE,BLOCKED_SINK->Blocks.CHEST.defaultBlockState();
        case CASH_HOPPER,BLOCKED_HOPPER->Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING,Direction.EAST);
        case CORE_A,CORE_B->Blocks.IRON_BLOCK.defaultBlockState();
        default->throw new IllegalArgumentException("UNKNOWN_CELL "+id);
    };}
    /** Load only the handful of initial fixture chunks during setup; no force-load tickets.
     *  The NPC unload test later checks ordinary hasChunkAt without loading anything.
     */
    void prepareChunks(){
        for(int i=0;i<DELTAS.length;i++){
            BlockPos p=at(i);level.getChunk(p.getX()>>4,p.getZ()>>4);
        }
        var p=npc();level.getChunk(p.getX()>>4,p.getZ()>>4);
    }
    boolean preflight(){
        for(int i=0;i<DELTAS.length;i++){
            BlockPos p=at(i);
            if(!level.hasChunkAt(p)||!level.getBlockState(p).isAir())return false;
            if(DELTAS[i][1]==0 && !level.getBlockState(p.below()).is(Blocks.GRASS_BLOCK))return false;
        }
        return level.hasChunkAt(npc())&&level.getBlockState(npc()).isAir();
    }
    boolean build(A0B2Evidence out){
        if(!preflight()){out.result("B2_FIXTURE_PREFLIGHT","FAIL","BLOCKED_OR_NON_NATURAL_ABORT_NO_WRITES");return false;}
        for(int i=0;i<DELTAS.length;i++){
            if(i==JOURNAL||i==UNWRITTEN)continue;
            if(!level.setBlock(at(i),block(i),3)||!level.getBlockState(at(i)).equals(block(i))){
                out.result("B2_FIXTURE_BUILD","FAIL","BLOCK_WRITE_NOT_CONFIRMED_"+i);return false;
            }
        }
        out.result("B2_FIXTURE_PREFLIGHT","PASS","ALL_15_FREE_CELLS_AND_NATURAL_GROUND_CHECKED");
        out.result("B2_FIXTURE_BUILD","PASS","13_PHYSICAL_CELLS_READBACK;2_JOURNAL_CELLS_LEFT_AIR");
        return true;
    }
}
