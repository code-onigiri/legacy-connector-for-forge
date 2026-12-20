package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.advancements.Advancement;
import net.minecraft.network.chat.Component;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerPlayer;
import dev.modding.legacyconnector.v1_7_10.bridge.Achievements1710;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** The chat line of an advancement made from a legacy achievement is 1.7.10's "%s has just earned the achievement %s". */
@Mixin(PlayerAdvancements.class)
public abstract class AdvancementAnnouncementAchievementMixin {
    @Shadow
    private ServerPlayer player;

    @ModifyArg(method = "award", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/players/PlayerList;broadcastSystemMessage(Lnet/minecraft/network/chat/Component;Z)V"),
            index = 0, require = 0)
    private Component legacyconnector$achievementAnnouncement(Component original, @Local(argsOnly = true) Advancement advancement) {
        if (Achievements1710.isAchievement(advancement.getId())) {
            return Component.translatableWithFallback("legacyconnector.chat.achievement", "%s has just earned the achievement %s",
                    player.getDisplayName(), advancement.getChatComponent());
        }
        return original;
    }
}
