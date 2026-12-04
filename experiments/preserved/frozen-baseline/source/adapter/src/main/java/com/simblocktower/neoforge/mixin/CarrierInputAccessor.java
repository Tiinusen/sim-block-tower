package com.simblocktower.neoforge.mixin;

import net.minecraft.client.player.ClientInput;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 26.3 KeyboardInput.tick computes moveVector before MovementInputUpdateEvent.
 * Clear the actual vector as well as key flags, only during guided player custody. */
@Mixin(ClientInput.class)
public interface CarrierInputAccessor {
    @Accessor("moveVector") void sbt$setMoveVector(Vec2 vector);
}
