package com.simblocktower.neoforge;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.bus.api.IEventBus;
import java.util.*;

/** Fixed full-wall call panel, with one yellow button on the corridor-facing face.
 * No item, redstone behavior, block entity or authority from block identity alone. */
final class NativeLiftCallBlocks {
    private NativeLiftCallBlocks(){}
    private static final DeferredRegister.Blocks BLOCKS=DeferredRegister.createBlocks("simblocktower");
    private static final Map<String,DeferredBlock<Block>> CALLS=registerBlocks();
    private static Map<String,DeferredBlock<Block>> registerBlocks(){
        var result=new LinkedHashMap<String,DeferredBlock<Block>>();
        for(var face:List.of("north","south","west","east"))result.put("lift-call-"+face,BLOCKS.registerSimpleBlock("lift_call_"+face,()->BlockBehaviour.Properties.of().strength(1.5f)));
        return Map.copyOf(result);
    }
    static void register(IEventBus bus){BLOCKS.register(bus);}
    static Map<String,BlockState> states(){var map=new LinkedHashMap<String,BlockState>();CALLS.forEach((k,v)->map.put(k,v.get().defaultBlockState()));return Map.copyOf(map);}
}
