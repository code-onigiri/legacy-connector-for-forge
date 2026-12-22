package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.nbt.ListTag;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesGame1122;
import dev.modding.legacyconnector.v1_12_2.bridge.Stacks1122;
import dev.modding.legacyconnector.v1_12_2.bridge.StoredEnchantments1122;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraftforge.common.extensions.IForgeItemStack;
import org.spongepowered.asm.mixin.Mixin;

/** Forge distinguishes effective enchantments from raw NBT, which must not acquire temporary bonuses. */
@CoremodHook
@Mixin(ItemStack.class)
public abstract class ForgeStackEnchantments1122Mixin implements IForgeItemStack, StoredEnchantments1122.HarvestTool {
    @Unique private Map<Enchantment, Integer> legacyconnector$harvestLevels;

    @Override
    public void legacyconnector$snapshotEnchantments() {
        var stack = (ItemStack) (Object) this;
        var base = stack.getItem().getAllEnchantments(stack);
        var effective = StoredEnchantments1122.effective(stack, base);
        if (!effective.equals(base)) legacyconnector$harvestLevels = effective;
    }

    @ModifyExpressionValue(method = "getTooltipLines", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getEnchantmentTags()Lnet/minecraft/nbt/ListTag;"))
    private ListTag legacyconnector$tooltipEnchantments(ListTag tags) {
        var hook = CoremodSitesGame1122.TOOLTIP_ENCHANTMENTS;
        if (!hook.active()) return tags;
        return StoredEnchantments1122.modifiedTags(hook, (ItemStack) (Object) this, tags);
    }

    @Override
    public int getEnchantmentLevel(Enchantment enchantment) {
        if (legacyconnector$harvestLevels != null) return legacyconnector$harvestLevels.getOrDefault(enchantment, 0);
        var stack = (ItemStack) (Object) this;
        int level = stack.getItem().getEnchantmentLevel(stack, enchantment);
        var hook = CoremodSitesGame1122.ENCHANTMENT_LEVEL;
        if (!hook.active() || stack.isEmpty()) return level;
        var legacy = CoremodSitesGame1122.legacyEnchantment(BuiltInRegistries.ENCHANTMENT.wrapAsHolder(enchantment));
        if (legacy == null) return level;
        return (int) hook.modify(0, level, legacy, Stacks1122.view(stack));
    }

    @Override
    public Map<Enchantment, Integer> getAllEnchantments() {
        if (legacyconnector$harvestLevels != null) return legacyconnector$harvestLevels;
        var stack = (ItemStack) (Object) this;
        var levels = stack.getItem().getAllEnchantments(stack);
        if (!CoremodSitesGame1122.ENCHANTMENT_MAP.active() || stack.isEmpty()) return levels;
        return StoredEnchantments1122.effective(stack, levels);
    }
}
