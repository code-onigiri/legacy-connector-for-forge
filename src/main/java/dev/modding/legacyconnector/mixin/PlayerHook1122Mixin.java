package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.injection.At;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesMore1122;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Coremod hook sites (generic, {@code CoremodSitesMore1122.ELYTRA_STACK}, {@code ELYTRA_START_SERVER}, {@code PLAYER_NO_CLIP}, {@code CONTAINER_KEPT}): 1.12.2 coremods answer the stack worn as an elytra when a player starts gliding (and call a hook with it on the server), answer the player's no-clip flag, and keep an open container from being closed. A no-op without such a hook.
 */
@CoremodHook
@Mixin(Player.class)
public abstract class PlayerHook1122Mixin {
    @WrapOperation(method = "tryToStartFallFlying", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;getItemBySlot(Lnet/minecraft/world/entity/EquipmentSlot;)Lnet/minecraft/world/item/ItemStack;"), require = 0)
    private ItemStack legacyconnector$coremodElytraStart(Player self, EquipmentSlot slot, Operation<ItemStack> original) {
        ItemStack stack = original.call(self, slot);
        if (slot != EquipmentSlot.CHEST) return stack;
        if (CoremodSitesMore1122.ELYTRA_STACK.listed()) stack = CoremodSitesMore1122.elytraStack(self, stack);
        if (self instanceof ServerPlayer && CoremodSitesMore1122.ELYTRA_START_SERVER.listed()) {
            CoremodSitesMore1122.elytraStart(CoremodSitesMore1122.ELYTRA_START_SERVER, self, stack);
        }
        return stack;
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;isSpectator()Z", ordinal = 0), require = 0)
    private boolean legacyconnector$coremodPlayerNoClip(Player self, Operation<Boolean> original) {
        boolean value = original.call(self); // the first read is noPhysics = isSpectator()
        return CoremodSitesMore1122.PLAYER_NO_CLIP.listed() ? CoremodSitesMore1122.playerNoClip(self, value) : value;
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;stillValid(Lnet/minecraft/world/entity/player/Player;)Z"), require = 0)
    private boolean legacyconnector$coremodContainerKept(AbstractContainerMenu menu, Player player, Operation<Boolean> original) {
        if (CoremodSitesMore1122.CONTAINER_KEPT.listed() && !CoremodSitesMore1122.containerChecked(player)) return true;
        return original.call(menu, player);
    }
}
