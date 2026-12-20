package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.level.block.state.BlockState;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site (generic, {@code CoremodSitesWorld.PICKAXE_TAKES}/{@code PICKAXE_SPEED}): 1.7.10 coremods answered the dig speed of every
 * pickaxe (pickaxes that also break glass fast). Modern pickaxes only (legacy ones ask in the shim); a no-op without such hooks.
 */
@CoremodHook
@Mixin(Item.class)
public abstract class PickaxeSpeedHookMixin {
    @ModifyReturnValue(method = "getDestroySpeed", at = @At("RETURN"), require = 0)
    private float legacyconnector$coremodPickaxe(float speed, ItemStack stack, BlockState state) {
        if (!CoremodSitesWorld.PICKAXE_TAKES.listed() || !((Object) this instanceof PickaxeItem)) return speed;
        return CoremodSitesWorld.pickaxeSpeed(stack, state, speed);
    }
}
