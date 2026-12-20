package dev.modding.legacyconnector.mixin;

import net.minecraft.world.entity.WalkAnimationState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The fields of a living entity's walk animation: legacy mods write {@code limbSwing}, {@code limbSwingAmount} and {@code prevLimbSwingAmount} themselves. */
@Mixin(WalkAnimationState.class)
public interface WalkAnimationAccess {
    @Accessor("position") float legacyconnector$position();

    @Accessor("position") void legacyconnector$position(float v);

    @Accessor("speedOld") float legacyconnector$speedOld();

    @Accessor("speedOld") void legacyconnector$speedOld(float v);
}
