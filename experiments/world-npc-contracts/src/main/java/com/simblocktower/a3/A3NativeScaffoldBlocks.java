package com.simblocktower.a3;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.bus.api.IEventBus;

/** Disposable, no-collision, real world-block scaffold for D1 experiments. */
public final class A3NativeScaffoldBlocks {
    private A3NativeScaffoldBlocks() {}
    public static final DeferredRegister.Blocks BLOCKS=DeferredRegister.createBlocks(WorldNpcProbe.MOD_ID);
    public static final DeferredBlock<Block> TEST_SCAFFOLD=BLOCKS.registerSimpleBlock(
        "temporary_scaffold", () -> BlockBehaviour.Properties.of().noCollision().noOcclusion().strength(0.2f));
    public static void register(IEventBus bus){ BLOCKS.register(bus); }
}
