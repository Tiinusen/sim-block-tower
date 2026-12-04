package com.simblocktower.k3.mixin;

import com.simblocktower.k3.PaletteObservationAccess;
import com.simblocktower.k3.MutationEpoch;
import com.simblocktower.k3.CellMutationWatch;

import net.minecraft.world.level.chunk.PalettedContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Source candidate for Minecraft 26.3. No cancellation or replacement of vanilla behavior.
 * Exact descriptors checked against published 26.3 signatures, NOT yet compiled/applied on 26.3.0.103.
 * The private and public storage routes are both watched. Nested entries are intentional; only
 * unchanged, balanced epochs matter, not exact counts. No hook means no continuity witness. */
@Mixin(PalettedContainer.class)
public abstract class PaletteMutationMixin implements PaletteObservationAccess {
    @Unique private volatile MutationEpoch sbt$mutationEpoch;
    @Override public MutationEpoch sbt$observePalette(Thread owner){
        if(Thread.currentThread()!=owner)throw new IllegalStateException("watch outside owner");
        if(sbt$mutationEpoch==null)sbt$mutationEpoch=new MutationEpoch(owner);
        return sbt$mutationEpoch;
    }
    @Unique private volatile CellMutationWatch sbt$cell;
    @Override public MutationEpoch sbt$observeCell(Thread owner,int x,int y,int z){
        if(Thread.currentThread()!=owner)throw new IllegalStateException("watch outside owner");
        if(sbt$cell==null)sbt$cell=new CellMutationWatch(x,y,z,new MutationEpoch(owner));
        if(!sbt$cell.matches(x,y,z))throw new IllegalStateException("one diagnostic cell per palette");
        return sbt$cell.epoch();
    }
    @Unique private void sbt$begin(){var e=sbt$mutationEpoch;if(e!=null)e.begin();}
    @Unique private void sbt$end(){var e=sbt$mutationEpoch;if(e!=null)e.end();}
    @Unique private void sbt$cellBegin(int x,int y,int z){sbt$begin();var w=sbt$cell;if(w!=null)w.begin(x,y,z);}
    @Unique private void sbt$cellEnd(int x,int y,int z){var w=sbt$cell;if(w!=null)w.end(x,y,z);sbt$end();}
    @Inject(method={"getAndSet(IIILjava/lang/Object;)Ljava/lang/Object;","getAndSetUnchecked(IIILjava/lang/Object;)Ljava/lang/Object;"},at=@At("HEAD"),require=2)
    private void sbt$beforeCellSwap(int x,int y,int z,Object value,CallbackInfoReturnable<Object> ci){sbt$cellBegin(x,y,z);}
    @Inject(method={"getAndSet(IIILjava/lang/Object;)Ljava/lang/Object;","getAndSetUnchecked(IIILjava/lang/Object;)Ljava/lang/Object;"},at=@At("RETURN"),require=2)
    private void sbt$afterCellSwap(int x,int y,int z,Object value,CallbackInfoReturnable<Object> ci){sbt$cellEnd(x,y,z);}
    @Inject(method="getAndSet(ILjava/lang/Object;)Ljava/lang/Object;",at=@At("HEAD"),require=1)
    private void sbt$beforeSwap(CallbackInfoReturnable<Object> ci){sbt$begin();}
    @Inject(method="getAndSet(ILjava/lang/Object;)Ljava/lang/Object;",at=@At("RETURN"),require=1)
    private void sbt$afterSwap(CallbackInfoReturnable<Object> ci){sbt$end();}
    @Inject(method="set(IIILjava/lang/Object;)V",at=@At("HEAD"),require=1)
    private void sbt$beforeCellSet(int x,int y,int z,Object value,CallbackInfo ci){sbt$cellBegin(x,y,z);}
    @Inject(method="set(IIILjava/lang/Object;)V",at=@At("RETURN"),require=1)
    private void sbt$afterCellSet(int x,int y,int z,Object value,CallbackInfo ci){sbt$cellEnd(x,y,z);}
    @Inject(method={"set(ILjava/lang/Object;)V","read(Lnet/minecraft/network/FriendlyByteBuf;)V"},at=@At("HEAD"),require=2)
    private void sbt$beforeSet(CallbackInfo ci){sbt$begin();}
    @Inject(method={"set(ILjava/lang/Object;)V","read(Lnet/minecraft/network/FriendlyByteBuf;)V"},at=@At("RETURN"),require=2)
    private void sbt$afterSet(CallbackInfo ci){sbt$end();}
    @Inject(method="onResize(ILjava/lang/Object;)I",at=@At("HEAD"),require=1)
    private void sbt$beforeResize(CallbackInfoReturnable<Integer> ci){sbt$begin();}
    @Inject(method="onResize(ILjava/lang/Object;)I",at=@At("RETURN"),require=1)
    private void sbt$afterResize(CallbackInfoReturnable<Integer> ci){sbt$end();}
}
