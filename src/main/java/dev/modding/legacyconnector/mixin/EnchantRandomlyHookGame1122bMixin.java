package dev.modding.legacyconnector.mixin;

import java.util.Optional;
import net.minecraft.core.HolderSet;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.EnchantRandomlyFunction;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesGame1122b;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Coremod hook site (generic, {@code CoremodSitesGame1122b.ENCHANT_RANDOMLY}): 1.12.2 coremods carry the whole "enchant randomly" loot function out
 * ({@code EnchantRandomly.apply}), with the function's enchantments as 1.12 ones (none: any enchantment). A no-op without such a hook.
 */
@CoremodHook
@Mixin(EnchantRandomlyFunction.class)
public abstract class EnchantRandomlyHookGame1122bMixin {
    @Shadow @Final private Optional<HolderSet<Enchantment>> options;

    @Inject(method = "run", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$coremodG2bEnchantRandomly(ItemStack stack, LootContext context, CallbackInfoReturnable<ItemStack> cir) {
        if (!CoremodSitesGame1122b.ENCHANT_RANDOMLY.listed()) return;
        ItemStack result = CoremodSitesGame1122b.enchantRandomly(stack, context, options);
        if (result != null) cir.setReturnValue(result);
    }
}
