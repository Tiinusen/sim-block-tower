package com.simblocktower.a0;

import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.item.*;
import java.util.*;

/** Disposable two-chunk static-block fixture. No real room or load-bearing body. */
final class GuFixture {
    final ServerLevel level;
    final BlockPos[] a,c,negative;
    final BlockPos chest,above,below,near,away;
    private final List<BlockPos> all;
    private int writes;
    private GuFixture(ServerLevel l,BlockPos left){
        level=l; a=new BlockPos[]{left,left.offset(1,0,0)};
        c=new BlockPos[]{left.offset(0,0,3),left.offset(1,0,3)};
        negative=new BlockPos[]{left.offset(0,0,6),left.offset(1,0,6)};
        chest=left.offset(-3,1,9);above=chest.above();below=chest.below();
        near=left.offset(-5,1,6);away=left.offset(1024,2,1024);
        all=new ArrayList<>();all.addAll(Arrays.asList(a));all.addAll(Arrays.asList(c));all.addAll(Arrays.asList(negative));all.addAll(List.of(chest,above,below));
    }
    static GuFixture create(ServerPlayer p){
        ServerLevel l=p.level();int x=Math.floorDiv(p.blockPosition().getX()+32,16)*16-1;
        int z=Math.floorDiv(p.blockPosition().getZ()+16,16)*16+2;
        // Initial setup loads only the two fixture chunks, as in the real B2 setup.
        l.getChunk(x>>4,z>>4);l.getChunk((x+1)>>4,z>>4);
        int y=l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
        return new GuFixture(l,new BlockPos(x,y,z));
    }
    boolean loaded(BlockPos p){return level.hasChunkAt(p);}
    boolean allLoaded(){return all.stream().allMatch(this::loaded);}
    boolean allAbsent(){return all.stream().noneMatch(this::loaded);}
    boolean partial(){return !allAbsent()&&!allLoaded();}
    boolean preflight(){
        if(!allLoaded())return false;
        for(BlockPos p:all)if(!level.getBlockState(p).isAir())return false;
        for(BlockPos p:List.of(a[0],a[1],c[0],c[1],negative[0],negative[1],below))
            if(!level.getBlockState(p.below()).is(Blocks.GRASS_BLOCK))return false;
        return true;
    }
    boolean build(GuEvidence e){
        if(!preflight())return false;
        for(BlockPos[] pair:List.of(a,c,negative)){
            if(!write(pair[0],Blocks.AIR.defaultBlockState(),Blocks.STONE_BRICKS.defaultBlockState()))return false;
            // right-hand reserved cell deliberately remains AIR; intended target is glass
        }
        if(!write(chest,Blocks.AIR.defaultBlockState(),GuTreasury.BLOCK.get().defaultBlockState()))return false;
        if(!write(below,Blocks.AIR.defaultBlockState(),Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING,Direction.DOWN)))return false;
        if(!write(above,Blocks.AIR.defaultBlockState(),Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING,Direction.DOWN)))return false;
        if(!(level.getBlockEntity(above) instanceof HopperBlockEntity h))return false;
        h.setItem(0,new ItemStack(Items.EMERALD,1));h.setChanged();
        e.event("fixture_built","left_chunk",(a[0].getX()>>4)+","+(a[0].getZ()>>4),"right_chunk",(a[1].getX()>>4)+","+(a[1].getZ()>>4),"chest",xyz(chest));
        return true;
    }
    boolean baseMatches(BlockPos[] pair){return loaded(pair[0])&&loaded(pair[1])&&level.getBlockState(pair[0]).is(Blocks.STONE_BRICKS)&&level.getBlockState(pair[1]).isAir();}
    boolean targetMatches(BlockPos[] pair){return loaded(pair[0])&&loaded(pair[1])&&level.getBlockState(pair[0]).is(Blocks.IRON_BLOCK)&&level.getBlockState(pair[1]).is(Blocks.GLASS);}
    boolean project(BlockPos[] pair){
        // Validate entire two-chunk footprint before first write. No partial-ready commission.
        if(!baseMatches(pair))return false;
        return write(pair[0],Blocks.STONE_BRICKS.defaultBlockState(),Blocks.IRON_BLOCK.defaultBlockState())&&
               write(pair[1],Blocks.AIR.defaultBlockState(),Blocks.GLASS.defaultBlockState())&&targetMatches(pair);
    }
    boolean injectNegative(){return write(negative[1],Blocks.AIR.defaultBlockState(),Blocks.OBSIDIAN.defaultBlockState());}
    boolean negativeIntact(){return loaded(negative[0])&&loaded(negative[1])&&level.getBlockState(negative[0]).is(Blocks.STONE_BRICKS)&&level.getBlockState(negative[1]).is(Blocks.OBSIDIAN);}
    boolean write(BlockPos p,BlockState before,BlockState after){
        if(!loaded(p)||!level.getBlockState(p).equals(before))return false;
        if(!level.setBlock(p,after,3))return false;
        writes++;return level.getBlockState(p).equals(after);
    }
    int writes(){return writes;}
    boolean guardedCell(BlockPos p){return p.equals(chest)||p.equals(above)||p.equals(below)||Arrays.asList(a).contains(p)||Arrays.asList(c).contains(p)||Arrays.asList(negative).contains(p);}
    static String xyz(BlockPos p){return p.getX()+" "+p.getY()+" "+p.getZ();}
}
