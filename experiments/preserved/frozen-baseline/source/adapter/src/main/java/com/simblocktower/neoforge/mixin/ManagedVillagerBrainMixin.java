package com.simblocktower.neoforge.mixin;

import com.simblocktower.neoforge.NativeMovementController;
import com.simblocktower.neoforge.NativeStationPresence;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.npc.villager.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Scope the fence to managed bodies, not vanilla villagers or other Villager server logic.
 * PathNavigation/MoveControl and normal physics still run; never wake without applied fence.
 * Actual native application of the 26.3 Brain.tick descriptor remains an acceptance condition. */
@Mixin(Brain.class)
public abstract class ManagedVillagerBrainMixin implements NativeMovementController.BrainFence {
    @Inject(method="tick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;)V",at=@At("HEAD"),cancellable=true,require=1)
    private void sbt$managedBrain(ServerLevel level,LivingEntity body,CallbackInfo ci){
        if(body instanceof Villager v&&NativeStationPresence.marked(v))ci.cancel();
    }
}
