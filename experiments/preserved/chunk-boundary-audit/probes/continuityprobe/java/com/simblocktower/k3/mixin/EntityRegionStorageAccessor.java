package com.simblocktower.k3.mixin;
import net.minecraft.world.level.chunk.storage.EntityStorage;
import net.minecraft.world.level.chunk.storage.SimpleRegionStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
@Mixin(EntityStorage.class)
public interface EntityRegionStorageAccessor {
    @Accessor("simpleRegionStorage") SimpleRegionStorage sbt$regionStorage();
}
