package com.simblocktower.probe;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Explicit PoC STANDARD material boundary, separate from the station fixture.
 * PoC: two full-height STONE shaft sidewalls; IRON cabin floor/roof;
 * glass only in moving cabin end faces and deliberate exterior windows.
 * Test room partition/facade material is a disposable visual approximation,
 * not a final room-template designer decision.
 */
final class PoCLiftAppearance {
    private PoCLiftAppearance(){}
    static BlockState shaftWall(){return Blocks.POLISHED_ANDESITE.defaultBlockState();}
    static BlockState roomWall(){return Blocks.POLISHED_ANDESITE.defaultBlockState();}
    static BlockState roof(){return Blocks.IRON_BLOCK.defaultBlockState();}
    static BlockState cabinFloor(){return Blocks.IRON_BLOCK.defaultBlockState();}
    static BlockState cabinEnd(){return Blocks.GLASS.defaultBlockState();}
    static BlockState facade(int x,int dy){
        // Only limited external windows; never make an entire room of glass.
        boolean window=dy==2&&
            (x==-7||x==-6||x==0||x==1||x==8||x==9||x==15||x==16);
        return window?Blocks.GLASS.defaultBlockState():roomWall();
    }
}
