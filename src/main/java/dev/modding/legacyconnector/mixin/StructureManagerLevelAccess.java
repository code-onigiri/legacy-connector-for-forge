package dev.modding.legacyconnector.mixin;

import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.StructureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The level a structure manager was made for (the generation region for {@code forWorldGenRegion}'s), for 1.16 generator steps that took it. */
@Mixin(StructureManager.class)
public interface StructureManagerLevelAccess {
    @Accessor("level")
    LevelAccessor legacyconnector$level();
}
