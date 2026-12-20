package dev.modding.legacyconnector.mixin;

import com.mojang.authlib.GameProfile;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesMore1122;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Coremod hook sites (generic, {@code CoremodSitesMore1122.WORLD_INFO_SENT}, {@code OPS_CHANGED}): 1.12.2 coremods call hooks first thing when the server sends a player the world info and when the operator list changes. A no-op without such a hook.
 */
@CoremodHook
@Mixin(PlayerList.class)
public abstract class PlayerListHook1122Mixin {
    @Inject(method = "sendLevelInfo", at = @At("HEAD"), require = 0)
    private void legacyconnector$coremodWorldInfoSent(ServerPlayer player, ServerLevel level, CallbackInfo ci) {
        if (CoremodSitesMore1122.WORLD_INFO_SENT.listed()) CoremodSitesMore1122.entityFires(CoremodSitesMore1122.WORLD_INFO_SENT, player);
    }

    @Inject(method = "op", at = @At("HEAD"), require = 0)
    private void legacyconnector$coremodOpAdded(GameProfile profile, CallbackInfo ci) {
        if (CoremodSitesMore1122.OPS_CHANGED.listed()) CoremodSitesMore1122.opsChanged(profile);
    }

    @Inject(method = "deop", at = @At("HEAD"), require = 0)
    private void legacyconnector$coremodOpRemoved(GameProfile profile, CallbackInfo ci) {
        if (CoremodSitesMore1122.OPS_CHANGED.listed()) CoremodSitesMore1122.opsChanged(profile);
    }
}
