package com.simblocktower.k3.mixin;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
/** Diagnostic access to vanilla's existing entity storage owner, never a new writer. */
@Mixin(ServerLevel.class)
public interface ServerLevelEntityStorageAccessor {
    @Accessor("entityManager") PersistentEntitySectionManager<Entity> sbt$entityManager();
}
