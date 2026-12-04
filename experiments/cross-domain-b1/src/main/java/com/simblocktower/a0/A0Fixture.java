package com.simblocktower.a0;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import java.util.*;

/** Disposable fixture; refuses non-air cells rather than clearing the player's world. */
final class A0Fixture {
    static final int GOLD=0,AMBIGUOUS=1,SENTINEL=2,ROOM_A=3,ROOM_B=4,ROOM_C=5,ROOM_D=6,
        MANUAL_CHEST=7,HOPPER=8,HOPPER_SOURCE=9,HOPPER_SINK=10,CORE_A=11,CORE_B=12,GATEWAY_CELL=13,BLOCKED_SOURCE=14,BLOCKED_HOPPER=15,BLOCKED_SINK=16;
    private static final int[][] OFFSETS={{0,0,0},{1,0,0},{2,0,0},
        {0,0,3},{1,0,3},{2,0,3},{2,0,4},
        {4,0,0},{7,0,1},{7,1,1},{8,0,1},{12,0,0},{16,0,0},{3,0,0},{12,1,4},{12,0,4},{13,0,4}};
    static final int COUNT=OFFSETS.length;
    final ServerLevel level;
    final BlockPos base;
    A0Fixture(ServerLevel level,BlockPos base){this.level=level;this.base=base;}
    BlockPos at(int index){int[] d=OFFSETS[index];return base.offset(d[0],d[1],d[2]);}
    BlockPos villager(){return base.offset(10,0,2);}
    static BlockPos anchor(ServerLevel world,int x,int z){
        int y=world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z)-1;
        if(!world.getBlockState(new BlockPos(x,y,z)).is(Blocks.GRASS_BLOCK))
            throw new IllegalStateException("NO_NATURAL_SUPERFLAT_GRASS:"+x+","+y+","+z);
        return new BlockPos(x,y+1,z);
    }
    boolean preflight(){
        for(int n=0;n<COUNT;n++){
            BlockPos p=at(n);
            if(!level.hasChunkAt(p)||!level.getBlockState(p).isAir())return false;
            if(!level.getBlockState(new BlockPos(p.getX(),base.getY()-1,p.getZ())).is(Blocks.GRASS_BLOCK))return false;
        }
        return level.getBlockState(villager()).isAir();
    }
    static BlockState expected(int id){return switch(id){
        case GOLD->Blocks.GOLD_BLOCK.defaultBlockState();
        case AMBIGUOUS,CORE_A,CORE_B->Blocks.IRON_BLOCK.defaultBlockState();
        case GATEWAY_CELL->Blocks.LAPIS_BLOCK.defaultBlockState();
        case SENTINEL->Blocks.WOOL.pick(DyeColor.RED).defaultBlockState();
        case ROOM_A,ROOM_B,ROOM_C,ROOM_D->Blocks.STONE_BRICKS.defaultBlockState();
        case MANUAL_CHEST,HOPPER_SOURCE,HOPPER_SINK,BLOCKED_SOURCE,BLOCKED_SINK->Blocks.CHEST.defaultBlockState();
        case HOPPER,BLOCKED_HOPPER->Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING,Direction.EAST);
        default -> throw new IllegalArgumentException("unknown cell "+id);
    };}
    boolean build(A0Evidence out){
        if(!preflight()){out.result("FIXTURE_PREFLIGHT","FAIL","NON_AIR_OR_NO_GRASS_ABORT_NO_WRITES");return false;}
        for(int i=0;i<COUNT;i++){
            if(i==GATEWAY_CELL)continue; // written through the real I0 WorldCellsPort
            if(!level.setBlock(at(i),expected(i),3)||!level.getBlockState(at(i)).equals(expected(i))){
                out.result("FIXTURE_BUILD","FAIL","UNCONFIRMED_WORLD_WRITE_INDEX="+i);
                return false;
            }
        }
        out.result("FIXTURE_PREFLIGHT","PASS","ALL_17_OWNED_CELLS_AIR_AND_GROUND_NATURAL");
        out.result("FIXTURE_BUILD","PASS","16_DIRECT_BLOCK_READBACKS_CONFIRMED_PLUS_ONE_GATEWAY_CELL_PENDING");
        return true;
    }
    boolean roomValid(){for(int i=ROOM_A;i<=ROOM_D;i++)if(!level.getBlockState(at(i)).is(Blocks.STONE_BRICKS))return false;return true;}
    void roomRegression(A0Evidence out){
        boolean before=roomValid();BlockPos changed=at(ROOM_B);
        boolean remove=level.setBlock(changed,Blocks.AIR.defaultBlockState(),3);
        boolean invalid=!roomValid();
        boolean restore=level.setBlock(changed,expected(ROOM_B),3)&&roomValid();
        out.result("ROOM_REVISION_READBACK",before&&remove&&invalid&&restore?"PASS":"FAIL",
            "VALID_INVALID_VALID="+before+"/"+invalid+"/"+restore+";ISOLATED_GEOMETRY_ORACLE_NOT_FULL_ROOM_PARSER");
    }
    String inspect(int id){return level.getBlockState(at(id)).toString();}
    int trackedChanges(){int n=0;for(int i=0;i<COUNT;i++)if(!level.getBlockState(at(i)).equals(expected(i)))n++;return n;}
}
