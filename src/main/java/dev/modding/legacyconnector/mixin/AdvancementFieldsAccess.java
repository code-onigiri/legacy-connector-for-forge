package dev.modding.legacyconnector.mixin;

import java.util.Map;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.Criterion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Accessors for mutating loaded {@link Advancement} criteria and requirements in place.
 */
@Mixin(Advancement.class)
public interface AdvancementFieldsAccess {
    @Mutable @Accessor("criteria") void legacyconnector$setCriteria(Map<String, Criterion> criteria);

    @Mutable @Accessor("requirements") void legacyconnector$setRequirements(String[][] requirements);
}
