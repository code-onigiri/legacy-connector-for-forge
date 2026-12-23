package dev.modding.legacyconnector.mixin;

import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * The player whose advancements these are (private in 1.20.1), and the parts 1.12 mods read as fields of PlayerAdvancements: the progress by
 * advancement, the visible advancements, and marking an advancement's tree for a visibility update (1.12's {@code visibilityChanged}).
 */
@Mixin(PlayerAdvancements.class)
public interface PlayerAdvancementsPlayerAccess {
    @Accessor("player")
    ServerPlayer legacyconnector$player();

    @Accessor("progress")
    java.util.Map<net.minecraft.advancements.Advancement, net.minecraft.advancements.AdvancementProgress> legacyconnector$progress();

    @Accessor("visible")
    java.util.Set<net.minecraft.advancements.Advancement> legacyconnector$visible();

    @Invoker("markForVisibilityUpdate")
    void legacyconnector$markForVisibilityUpdate(net.minecraft.advancements.Advancement advancement);
}
