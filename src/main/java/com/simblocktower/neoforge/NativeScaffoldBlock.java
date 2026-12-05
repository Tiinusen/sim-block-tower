package com.simblocktower.neoforge;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.bus.api.IEventBus;

/** Real no-collision world support, not a vanilla ladder or a BlockDisplay.
 * A3 v27–29 recipe. Composition registers once on the mod bus; placement and
 * retirement remain exclusively under NativeScaffoldAccess/Gateway. No item. */
public final class NativeScaffoldBlock {
    private NativeScaffoldBlock(){}
    private static final DeferredRegister.Blocks BLOCKS=DeferredRegister.createBlocks("simblocktower");
    private static final DeferredBlock<Block> SUPPORT=BLOCKS.registerSimpleBlock("temporary_scaffold",
        ()->BlockBehaviour.Properties.of().noCollision().noOcclusion().strength(.2f));
    public static void register(IEventBus bus){BLOCKS.register(bus);}
    public static BlockState state(){return SUPPORT.get().defaultBlockState();}
}
