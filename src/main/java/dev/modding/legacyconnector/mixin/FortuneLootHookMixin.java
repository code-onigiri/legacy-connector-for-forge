package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.ApplyBonusCount;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site (generic, {@code CoremodSitesWorld.FORTUNE}): 1.7.10 coremods changed the fortune level a block was mined with (1.21 reads it
 * from the tool in the loot table; the miner is the loot context's entity). A no-op without such hooks.
 */
@CoremodHook
@Mixin(ApplyBonusCount.class)
public abstract class FortuneLootHookMixin {
    @WrapOperation(method = "run", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getItemEnchantmentLevel(Lnet/minecraft/world/item/enchantment/Enchantment;Lnet/minecraft/world/item/ItemStack;)I"),
            require = 0)
    private int legacyconnector$coremodFortune(Enchantment enchantment, ItemStack tool, Operation<Integer> original, ItemStack stack, LootContext context) {
        int level = original.call(enchantment, tool);
        if (!CoremodSitesWorld.FORTUNE.listed()) return level;
        return CoremodSitesWorld.enchantLevel(net.minecraft.core.Holder.direct(enchantment), context.getParamOrNull(LootContextParams.THIS_ENTITY), level);
    }
}
