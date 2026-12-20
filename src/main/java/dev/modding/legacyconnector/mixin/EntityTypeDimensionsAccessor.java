package dev.modding.legacyconnector.mixin;

import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Sets an entity type's size after it is built: a legacy type's size is known only once its entity's constructor ran ({@code LegacyTypeSize}). */
@Mixin(EntityType.class)
public interface EntityTypeDimensionsAccessor {
    @Mutable
    @Accessor("dimensions")
    void legacyconnector$setDimensions(EntityDimensions dimensions);
}
