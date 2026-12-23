package dev.modding.legacyconnector.v1_12_2.bridge;

import dev.modding.legacyconnector.core.Ids;
import dev.modding.legacyconnector.core.registry.LegacyRegistrar;
import java.util.Arrays;
import legacyconnector.v1_12_2.net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.world.entity.MobType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;

/** Forge 1.20.1 enchantments are registry objects, not data pack definitions. */
public final class Enchantments1122 {
    private Enchantments1122() {}

    /** The modern id of a legacy enchantment's registry name (vanilla ones keep theirs). */
    public static ResourceLocation modernId(legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation name) {
        if (name == null) return null;
        return ResourceLocation.tryBuild(Ids.modernModId(name.getNamespace()), Ids.normalizePath(name.getPath()));
    }

    public static void register() {
        for (var old : Registries1122.ENCHANTMENTS.getValues()) {
            var id = modernId(old.getRegistryName());
            if (id == null || id.getNamespace().equals("minecraft") || BuiltInRegistries.ENCHANTMENT.containsKey(id)) continue;
            var slots = Arrays.stream(old.mcc$slots()).map(s -> EquipmentSlot.valueOf(s.name())).toArray(EquipmentSlot[]::new);
            var modern = new Enchantment(Enchantment.Rarity.valueOf(old.getRarity().name()), EnchantmentCategory.BREAKABLE, slots) {
                @Override public String getDescriptionId() { return old.getName(); }
                @Override public int getMinLevel() { return old.getMinLevel(); }
                @Override public int getMaxLevel() { return old.getMaxLevel(); }
                @Override public int getMinCost(int level) { return old.getMinEnchantability(level); }
                @Override public int getMaxCost(int level) { return old.getMaxEnchantability(level); }
                @Override public boolean isTreasureOnly() { return old.isTreasureEnchantment(); }
                @Override public boolean isCurse() { return old.isCurse(); }
                @Override public float getDamageBonus(int level, MobType type) {
                    return old.calcDamageByCreature(level, type == MobType.UNDEAD ? EnumCreatureAttribute.UNDEAD
                            : type == MobType.ARTHROPOD ? EnumCreatureAttribute.ARTHROPOD
                            : type == MobType.ILLAGER ? EnumCreatureAttribute.ILLAGER : EnumCreatureAttribute.UNDEFINED);
                }
                @Override public int getDamageProtection(int level, net.minecraft.world.damagesource.DamageSource source) {
                    return old.calcModifierDamage(level, legacyconnector.v1_12_2.net.minecraft.util.DamageSource.mcc$of(source));
                }
                @Override public void doPostHurt(net.minecraft.world.entity.LivingEntity user, net.minecraft.world.entity.Entity attacker, int level) {
                    if (EntityBridge1122.wrap(user) instanceof legacyconnector.v1_12_2.net.minecraft.entity.EntityLivingBase view)
                        old.onUserHurt(view, EntityBridge1122.wrap(attacker), level);
                }
                @Override public void doPostAttack(net.minecraft.world.entity.LivingEntity user, net.minecraft.world.entity.Entity target, int level) {
                    if (EntityBridge1122.wrap(user) instanceof legacyconnector.v1_12_2.net.minecraft.entity.EntityLivingBase view)
                        old.onEntityDamaged(view, EntityBridge1122.wrap(target), level);
                }
                @Override public boolean isAllowedOnBooks() { return old.isAllowedOnBooks(); }
                @Override public boolean canEnchant(ItemStack stack) { return old.canApply(Stacks1122.view(stack)); }
                @Override public boolean canApplyAtEnchantingTable(ItemStack stack) {
                    return canEnchant(stack) && old.canApplyAtEnchantingTable(Stacks1122.view(stack));
                }
                @Override protected boolean checkCompatibility(Enchantment other) {
                    var legacy = CoremodSitesGame1122.legacyEnchantment(BuiltInRegistries.ENCHANTMENT.wrapAsHolder(other));
                    return legacy == null ? super.checkCompatibility(other) : old.isCompatibleWith(legacy);
                }
            };
            LegacyRegistrar.register(BuiltInRegistries.ENCHANTMENT, id, modern);
        }
    }
}
