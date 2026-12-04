package com.simblocktower.k3.mixin;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import net.minecraft.world.level.entity.EntityPersistentStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
@Mixin(PersistentEntitySectionManager.class)
public interface EntityManagerStorageAccessor {
    @Accessor("permanentStorage") EntityPersistentStorage<Entity> sbt$permanentStorage();
}
