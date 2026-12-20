package dev.modding.legacyconnector.mixin;

import net.minecraft.world.inventory.PlayerEnderChestContainer;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesGame1122b;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Coremod hook site (generic, {@code CoremodSitesGame1122b.ENDER_CHEST_SIZE}): 1.12.2 coremods answer the size of the ender chest (27); kept to one to
 * six rows, the screen shows them ({@code ChestMenuHookGame1122bMixin}). A no-op without such a hook.
 */
@CoremodHook
@Mixin(PlayerEnderChestContainer.class)
public abstract class PlayerEnderChestHookGame1122bMixin {
    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/SimpleContainer;<init>(I)V"), index = 0, require = 0)
    private static int legacyconnector$coremodG2bEnderChestSize(int size) {
        return CoremodSitesGame1122b.ENDER_CHEST_SIZE.listed() ? CoremodSitesGame1122b.enderChestSize(size) : size;
    }
}
