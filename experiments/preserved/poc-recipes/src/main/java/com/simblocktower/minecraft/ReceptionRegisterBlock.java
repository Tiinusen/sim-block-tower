package com.simblocktower.minecraft;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A real non-occluding small till, not an invisible full-cube collider.
 * Model elements match the shapes; adjacent spruce textures can render freely.
 */
public final class ReceptionRegisterBlock extends Block {
    private static final VoxelShape TILL=Shapes.or(
        Shapes.box(0,0,0,1,3.0/16,1),
        Shapes.box(4.0/16,3.0/16,4.0/16,12.0/16,12.0/16,12.0/16));
    public ReceptionRegisterBlock(Properties p){super(p.noOcclusion());}
    @Override protected VoxelShape getShape(BlockState state,BlockGetter world,BlockPos pos,CollisionContext context){return TILL;}
    @Override protected VoxelShape getCollisionShape(BlockState state,BlockGetter world,BlockPos pos,CollisionContext context){return TILL;}
}
