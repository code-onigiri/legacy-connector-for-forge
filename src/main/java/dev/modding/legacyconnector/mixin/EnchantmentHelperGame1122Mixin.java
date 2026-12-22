package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.modding.legacyconnector.v1_12_2.bridge.StoredEnchantments1122;
import java.util.Map;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesGame1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Coremod hook sites (generic, {@code CoremodSitesGame1122.TABLE_CANDIDATES/REMOVE_INCOMPATIBLE/CREATURE_DAMAGE/PROTECTION}): 1.12.2 coremods answered the
 * enchantments the enchanting table may roll ({@code EnchantmentHelper.getEnchantmentDatas}), removed the ones that cannot go with a chosen one
 * ({@code removeIncompatible}), and added to the damage bonus against a kind of creature ({@code getModifierForCreature}) and to armour protection
 * ({@code getEnchantmentModifierDamage}). The same steps of the 1.20.1 enchantment helper. A no-op without such hooks.
 */
@CoremodHook
@Mixin(EnchantmentHelper.class)
public abstract class EnchantmentHelperGame1122Mixin {
    @WrapOperation(method = "runIterationOnItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;getAllEnchantments()Ljava/util/Map;", remap = false))
    private static Map<Enchantment, Integer> legacyconnector$appliedEnchantments(ItemStack stack, Operation<Map<Enchantment, Integer>> original) {
        var hook = CoremodSitesGame1122.ITERATED_ENCHANTMENTS;
        if (!hook.active()) return original.call(stack);
        // 1.12 iterated tags instead of the enchantment map. Do not apply both bonuses.
        var stored = stack.getEnchantmentTags();
        var tags = StoredEnchantments1122.modifiedTags(hook, stack, stored);
        if (tags == stored) return stack.getItem().getAllEnchantments(stack);
        var levels = EnchantmentHelper.deserializeEnchantments(tags);
        var base = stack.getItem().getAllEnchantments(stack);
        if (!base.isEmpty()) {
            var raw = EnchantmentHelper.deserializeEnchantments(stored);
            base.forEach((enchantment, level) -> {
                if (!raw.containsKey(enchantment)) levels.putIfAbsent(enchantment, level);
            });
        }
        return levels;
    }

    @WrapMethod(method = "getAvailableEnchantmentResults", require = 0)
    private static List<EnchantmentInstance> legacyconnector$coremodTableCandidates(int level, ItemStack stack, boolean allowTreasure,
            Operation<List<EnchantmentInstance>> original) {
        if (!CoremodSitesGame1122.TABLE_CANDIDATES.listed()) return original.call(level, stack, allowTreasure);
        List<Holder<Enchantment>> offered = BuiltInRegistries.ENCHANTMENT.holders()
                .filter(h -> allowTreasure || !h.value().isTreasureOnly())
                .map(h -> (Holder<Enchantment>) h)
                .toList();
        List<EnchantmentInstance> answer = CoremodSitesGame1122.tableCandidates(level, stack, offered);
        return answer != null ? answer : original.call(level, stack, allowTreasure);
    }

    @Inject(method = "filterCompatibleEnchantments", at = @At("HEAD"), cancellable = true, require = 0)
    private static void legacyconnector$coremodRemoveIncompatible(List<EnchantmentInstance> list, EnchantmentInstance chosen, CallbackInfo ci) {
        if (CoremodSitesGame1122.REMOVE_INCOMPATIBLE.listed() && CoremodSitesGame1122.removeIncompatible(list, chosen)) ci.cancel();
    }

    @ModifyReturnValue(method = "modifyDamage", at = @At("RETURN"), require = 0)
    private static float legacyconnector$coremodCreatureDamage(float total, ServerLevel level, ItemStack tool, Entity target, DamageSource source, float damage) {
        if (!CoremodSitesGame1122.CREATURE_DAMAGE.listed()) return total;
        return CoremodSitesGame1122.creatureDamage(tool, target, source, total);
    }

    @ModifyReturnValue(method = "getDamageProtection", at = @At("RETURN"), require = 0)
    private static int legacyconnector$coremodProtection(int total, Iterable<ItemStack> stacks, DamageSource source) {
        if (!CoremodSitesGame1122.PROTECTION.listed()) return total;
        return CoremodSitesGame1122.protection(stacks, source, total);
    }
}
