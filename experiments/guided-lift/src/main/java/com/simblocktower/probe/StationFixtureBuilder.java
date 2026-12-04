package com.simblocktower.probe;

import com.simblocktower.core.StationLayout;
import com.simblocktower.core.ShaftPlan;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;

/** Disposable test environment only. One physical writer is supplied by the
 * projection's world journal; this class never writes worldblocks directly.
 * Structure and station controls are separate from cabin/traffic state.
 */
final class StationFixtureBuilder {
    @FunctionalInterface interface WorldEdit {
        boolean place(BlockPos pos, BlockState state, int flags);
    }
    private StationFixtureBuilder(){}

    static BlockState stationDoor(int side,boolean upper) {
        return Blocks.IRON_DOOR.defaultBlockState()
            .setValue(DoorBlock.FACING,Direction.SOUTH)
            .setValue(DoorBlock.HINGE,side==1?DoorHingeSide.LEFT:DoorHingeSide.RIGHT)
            .setValue(DoorBlock.HALF,upper?DoubleBlockHalf.UPPER:DoubleBlockHalf.LOWER);
    }
    static boolean build(BlockPos base,int floors,WorldEdit write) {
        StationLayout.verify();
        for(int f=0;f<floors;f++){
            int y=base.getY()+ShaftPlan.FLOOR_PITCH*f;
            for(int x=StationLayout.PUBLIC_MIN_X;x<=StationLayout.PUBLIC_MAX_X;x++)
                for(int z=12;z<=22;z++){
                    if(!write.place(new BlockPos(base.getX()+x,y,base.getZ()+z),Blocks.SMOOTH_STONE.defaultBlockState(),3))return false;
                    if(!write.place(new BlockPos(base.getX()+x,y+4,base.getZ()+z),PoCLiftAppearance.roomWall(),3))return false;
                }
            // PO C0.7.79 appearance contract: room walls are STONE, NOT a
            // full glass tunnel. Only limited outer-facade windows are glass.
            // Corridor remains three clear blocks, with separate room entrances.
            for(int x=StationLayout.PUBLIC_MIN_X;x<=StationLayout.PUBLIC_MAX_X;x++)
                for(int dy=1;dy<=3;dy++)for(int z:new int[]{16,22}){
                    BlockState block=z==22?PoCLiftAppearance.facade(x,dy):PoCLiftAppearance.roomWall();
                    if(!write.place(new BlockPos(base.getX()+x,y+dy,base.getZ()+z),block,3))return false;
                }
            for(int x:new int[]{StationLayout.PUBLIC_MIN_X,StationLayout.PUBLIC_MAX_X})
                for(int z=13;z<=22;z++)for(int dy=1;dy<=3;dy++)
                    if(!write.place(new BlockPos(base.getX()+x,y+dy,base.getZ()+z),PoCLiftAppearance.roomWall(),3))return false;
            for(int x:new int[]{-2,5,12})for(int dy=1;dy<=3;dy++)for(int z=17;z<=22;z++)
                if(!write.place(new BlockPos(base.getX()+x,y+dy,base.getZ()+z),PoCLiftAppearance.roomWall(),3))return false;
            for(int x:new int[]{8,9,14,15})for(int dy=1;dy<=2;dy++)
                if(!write.place(new BlockPos(base.getX()+x,y+dy,base.getZ()+16),Blocks.AIR.defaultBlockState(),3))return false;
            // Canonical 2-column iron door, framed in solid stone.
            for(int dy=1;dy<=3;dy++){
                if(!write.place(new BlockPos(base.getX(),y+dy,base.getZ()+12),PoCLiftAppearance.roomWall(),3))return false;
                if(!write.place(new BlockPos(base.getX()+ShaftPlan.STANDARD_ROOM_WIDTH-1,y+dy,base.getZ()+12),PoCLiftAppearance.roomWall(),3))return false;
            }
            for(int x=1;x<=2;x++)
                if(!write.place(new BlockPos(base.getX()+x,y+3,base.getZ()+12),PoCLiftAppearance.roomWall(),3))return false;
            for(int side=1;side<=2;side++)for(int dy=1;dy<=2;dy++)
                if(!write.place(new BlockPos(base.getX()+side,y+dy,base.getZ()+12),stationDoor(side,dy==2),2|16))return false;
            // PoC: fixed sidewalls are STONE, not glass. Cabin silhouette
            // keeps iron deck/roof and front/rear faces; no change in profile.
            for(int dy=1;dy<=4;dy++)for(int z=0;z<ShaftPlan.LANE_DEPTH;z++){
                if(!write.place(new BlockPos(base.getX(),y+dy,base.getZ()+z),PoCLiftAppearance.shaftWall(),3))return false;
                if(!write.place(new BlockPos(base.getX()+ShaftPlan.STANDARD_ROOM_WIDTH-1,y+dy,base.getZ()+z),PoCLiftAppearance.shaftWall(),3))return false;
            }
            BlockPos button=new BlockPos(base.getX()+StationLayout.CALL_BUTTON_X,y+2,base.getZ()+StationLayout.CALL_BUTTON_Z);
            if(!write.place(button.relative(Direction.NORTH),Blocks.GOLD_BLOCK.defaultBlockState(),3))return false;
            if(!write.place(button,Blocks.STONE_BUTTON.defaultBlockState()
                .setValue(ButtonBlock.FACE,AttachFace.WALL)
                .setValue(ButtonBlock.FACING,Direction.SOUTH),3))return false;
        }
        BlockPos finish=new BlockPos(base.getX()+16,base.getY()+1,base.getZ()+15);
        if(!write.place(finish.below(),Blocks.EMERALD_BLOCK.defaultBlockState(),3))return false;
        return write.place(finish,Blocks.STONE_BUTTON.defaultBlockState().setValue(ButtonBlock.FACE,AttachFace.FLOOR),3);
    }
}
