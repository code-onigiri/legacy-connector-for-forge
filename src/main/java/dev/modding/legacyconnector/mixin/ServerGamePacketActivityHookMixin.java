package dev.modding.legacyconnector.mixin;

import net.minecraft.network.protocol.game.ServerboundChatPacket;
import net.minecraft.network.protocol.game.ServerboundContainerButtonClickPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.network.protocol.game.ServerboundSignUpdatePacket;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Coremod hook site (generic, {@code CoremodSitesWorld.PLAYER_PACKET}): 1.7.10 coremods ran code at the start of the server's handlers of the
 * player's action packets (movement, digging, placing, clicks, chat, ...), mostly to notice that a player is active. Fired on the server
 * thread only (handlers that move themselves to it run twice; the network-thread pass is left out; chat and signs are moved there). A no-op
 * without such hooks.
 */
@CoremodHook
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketActivityHookMixin {
    @Shadow
    public ServerPlayer player;

    private void legacyconnector$active(java.util.function.Supplier<Object> packet) {
        if (CoremodSitesWorld.PLAYER_PACKET.listed()) CoremodSitesWorld.playerPacket(player, packet);
    }

    private void legacyconnector$activeLater() {
        if (!CoremodSitesWorld.PLAYER_PACKET.listed() || player == null) return;
        ServerPlayer p = player;
        p.server.execute(() -> CoremodSitesWorld.playerPacket(p, null));
    }

    @Inject(method = "handleMovePlayer", at = @At("HEAD"), require = 0)
    private void legacyconnector$move(ServerboundMovePlayerPacket packet, CallbackInfo ci) {
        legacyconnector$active(() -> CoremodSitesWorld.movePacket(player, packet));
    }

    @Inject(method = "handlePlayerInput", at = @At("HEAD"), require = 0)
    private void legacyconnector$input(ServerboundPlayerInputPacket packet, CallbackInfo ci) {
        legacyconnector$active(() -> new legacyconnector.v1_7_10.net.minecraft.network.play.client.C0CPacketInput());
    }

    @Inject(method = "handlePlayerAction", at = @At("HEAD"), require = 0)
    private void legacyconnector$dig(ServerboundPlayerActionPacket packet, CallbackInfo ci) {
        legacyconnector$active(() -> new legacyconnector.v1_7_10.net.minecraft.network.play.client.C07PacketPlayerDigging());
    }

    @Inject(method = "handleUseItemOn", at = @At("HEAD"), require = 0)
    private void legacyconnector$useOn(ServerboundUseItemOnPacket packet, CallbackInfo ci) {
        legacyconnector$active(() -> new legacyconnector.v1_7_10.net.minecraft.network.play.client.C08PacketPlayerBlockPlacement());
    }

    @Inject(method = "handleUseItem", at = @At("HEAD"), require = 0)
    private void legacyconnector$use(ServerboundUseItemPacket packet, CallbackInfo ci) {
        legacyconnector$active(() -> new legacyconnector.v1_7_10.net.minecraft.network.play.client.C08PacketPlayerBlockPlacement());
    }

    @Inject(method = "handleSetCarriedItem", at = @At("HEAD"), require = 0)
    private void legacyconnector$slot(ServerboundSetCarriedItemPacket packet, CallbackInfo ci) {
        legacyconnector$active(() -> new legacyconnector.v1_7_10.net.minecraft.network.play.client.C09PacketHeldItemChange(packet.getSlot()));
    }

    @Inject(method = "handleAnimate", at = @At("HEAD"), require = 0)
    private void legacyconnector$swing(ServerboundSwingPacket packet, CallbackInfo ci) {
        legacyconnector$active(null);
    }

    @Inject(method = "handlePlayerCommand", at = @At("HEAD"), require = 0)
    private void legacyconnector$command(ServerboundPlayerCommandPacket packet, CallbackInfo ci) {
        legacyconnector$active(() -> new legacyconnector.v1_7_10.net.minecraft.network.play.client.C0BPacketEntityAction());
    }

    @Inject(method = "handleInteract", at = @At("HEAD"), require = 0)
    private void legacyconnector$interact(ServerboundInteractPacket packet, CallbackInfo ci) {
        legacyconnector$active(() -> new legacyconnector.v1_7_10.net.minecraft.network.play.client.C02PacketUseEntity());
    }

    @Inject(method = "handleContainerClose", at = @At("HEAD"), require = 0)
    private void legacyconnector$close(ServerboundContainerClosePacket packet, CallbackInfo ci) {
        legacyconnector$active(() -> new legacyconnector.v1_7_10.net.minecraft.network.play.client.C0DPacketCloseWindow(packet.getContainerId()));
    }

    @Inject(method = "handleContainerClick", at = @At("HEAD"), require = 0)
    private void legacyconnector$click(ServerboundContainerClickPacket packet, CallbackInfo ci) {
        legacyconnector$active(() -> new legacyconnector.v1_7_10.net.minecraft.network.play.client.C0EPacketClickWindow());
    }

    @Inject(method = "handleContainerButtonClick", at = @At("HEAD"), require = 0)
    private void legacyconnector$button(ServerboundContainerButtonClickPacket packet, CallbackInfo ci) {
        legacyconnector$active(null);
    }

    @Inject(method = "handleSetCreativeModeSlot", at = @At("HEAD"), require = 0)
    private void legacyconnector$creative(ServerboundSetCreativeModeSlotPacket packet, CallbackInfo ci) {
        legacyconnector$active(null);
    }

    @Inject(method = "handleChat", at = @At("HEAD"), require = 0)
    private void legacyconnector$chat(ServerboundChatPacket packet, CallbackInfo ci) {
        legacyconnector$activeLater();
    }

    @Inject(method = "handleSignUpdate", at = @At("HEAD"), require = 0)
    private void legacyconnector$sign(ServerboundSignUpdatePacket packet, CallbackInfo ci) {
        legacyconnector$activeLater();
    }
}
