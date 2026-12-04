package com.simblocktower.neoforge.mixin;

import com.simblocktower.neoforge.NativeStationPresence;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pair-scoped v64.1 policy; unlike historical OwnedVillager.isPushable=false,
 * never disables pushes with a player, foreign entity or unconfirmed body. */
@Mixin(Entity.class)
public abstract class ManagedVillagerPushMixin {
    @Inject(method="push(Lnet/minecraft/world/entity/Entity;)V",at=@At("HEAD"),cancellable=true,require=1)
    private void sbt$ownPair(Entity other,CallbackInfo ci){
        if(NativeStationPresence.softPair((Entity)(Object)this,other))ci.cancel();
    }
}
