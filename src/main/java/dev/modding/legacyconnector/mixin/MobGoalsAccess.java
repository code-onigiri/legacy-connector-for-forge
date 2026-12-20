package dev.modding.legacyconnector.mixin;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** A mob's goal selectors: legacy AI tasks added to a modern mob's view become goals there. */
@Mixin(Mob.class)
public interface MobGoalsAccess {
    @Accessor("goalSelector") GoalSelector legacyconnector$goals();

    @Accessor("targetSelector") GoalSelector legacyconnector$targets();
}
