package com.simblocktower.minecraft;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Compact counter props: one block per cell, with a physical shape that
 * approximates the approved low-poly geometry rather than a full cube.
 * Reception planning/ownership is NOT encoded in the generic block class.
 */
public final class ReceptionPropBlock extends Block {
    public enum Kind { DESK_BELL, PHONE, MONITOR, PRINTER }
    private final VoxelShape outline;
    public ReceptionPropBlock(Properties p,Kind kind){
        super(p.noOcclusion());
        outline=switch(kind){
            case DESK_BELL->Shapes.or(Shapes.box(3/16d,0,3/16d,13/16d,2/16d,13/16d),
                Shapes.box(4/16d,2/16d,4/16d,12/16d,7/16d,12/16d),
                Shapes.box(7/16d,7/16d,7/16d,9/16d,9/16d,9/16d));
            case PHONE->Shapes.or(Shapes.box(2/16d,0,3/16d,14/16d,4/16d,13/16d),
                Shapes.box(1/16d,4/16d,4/16d,15/16d,7/16d,12/16d));
            case MONITOR->Shapes.or(Shapes.box(6/16d,0,6/16d,10/16d,3/16d,10/16d),
                Shapes.box(2/16d,3/16d,6/16d,14/16d,13/16d,10/16d));
            case PRINTER->Shapes.or(Shapes.box(2/16d,0,3/16d,14/16d,8/16d,13/16d),
                Shapes.box(4/16d,8/16d,4/16d,12/16d,9/16d,12/16d));
        };
    }
    @Override protected VoxelShape getShape(BlockState state,BlockGetter world,BlockPos pos,CollisionContext context){return outline;}
    @Override protected VoxelShape getCollisionShape(BlockState state,BlockGetter world,BlockPos pos,CollisionContext context){return outline;}
}
