package dev.modding.legacyconnector.v1_12_2.bridge;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.ToIntFunction;
import legacyconnector.v1_12_2.net.minecraft.enchantment.EnchantmentHelper;
import legacyconnector.v1_12_2.net.minecraft.enchantment.EnchantmentProtection;
import legacyconnector.v1_12_2.net.minecraft.entity.EntityLivingBase;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import dev.modding.legacyconnector.mixinplugin.LegacyHookTargets;
import org.slf4j.LoggerFactory;

/**
 * The getters of 1.12.2's {@code EnchantmentHelper} and {@code EnchantmentProtection} that mods' mixins change (an "advanced looting" adds its levels to
 * {@code getLootingModifier}). The game asked them wherever such an enchantment counts; 1.21.1 reads the vanilla enchantment's data there and never
 * asks the legacy class. Where a mod hooks a getter, the difference it makes is added to the modern value; without a hook nothing is asked.
 */
public final class EnchantmentGetters1122 {
    private static final String HELPER = "legacyconnector/v1_12_2/net/minecraft/enchantment/EnchantmentHelper";
    private static final String PROTECTION = "legacyconnector/v1_12_2/net/minecraft/enchantment/EnchantmentProtection";
    private static final String LIVING = "(Llegacyconnector/v1_12_2/net/minecraft/entity/EntityLivingBase;";
    private static final String STACK = "(Llegacyconnector/v1_12_2/net/minecraft/item/ItemStack;)I";

    private EnchantmentGetters1122() {}

    /** Whether a mod hooks each getter; asked after the classes are loaded, which is when their mixins are recorded. */
    private static final class Hooked {
        static {
            try {
                Class.forName(EnchantmentHelper.class.getName(), true, EnchantmentGetters1122.class.getClassLoader());
                Class.forName(EnchantmentProtection.class.getName(), true, EnchantmentGetters1122.class.getClassLoader());
            } catch (ClassNotFoundException e) {
                throw new IllegalStateException(e);
            }
        }

        static final boolean LOOTING = LegacyHookTargets.hooked(HELPER, "getLootingModifier", LIVING + ")I");
        static final boolean KNOCKBACK = LegacyHookTargets.hooked(HELPER, "getKnockbackModifier", LIVING + ")I");
        static final boolean FIRE_ASPECT = LegacyHookTargets.hooked(HELPER, "getFireAspectModifier", LIVING + ")I");
        static final boolean EFFICIENCY = LegacyHookTargets.hooked(HELPER, "getEfficiencyModifier", LIVING + ")I");
        static final boolean LURE = LegacyHookTargets.hooked(HELPER, "getFishingSpeedBonus", STACK);
        static final boolean LUCK = LegacyHookTargets.hooked(HELPER, "getFishingLuckBonus", STACK);
        static final boolean BURNING = LegacyHookTargets.hooked(PROTECTION, "getFireTimeForEntity", LIVING + "I)I");
        static final boolean BLAST = LegacyHookTargets.hooked(PROTECTION, "getBlastDamageReduction", LIVING + "D)D");
    }

    /** The modern value with what the mods' hooks add to (or take off) the plain level; never below zero. */
    static float adjusted(float modern, int hooked, int plain) {
        return Math.max(0.0F, modern + hooked - plain);
    }

    /** What the hooks change of an entity's level of a vanilla enchantment; 0 when nothing hooks the getter. */
    private static int change(boolean hooked, Entity entity, String name, ToIntFunction<EntityLivingBase> getter) {
        if (!hooked || !(entity instanceof LivingEntity)) return 0;
        try {
            return EntityBridge1122.wrap(entity) instanceof EntityLivingBase view ? getter.applyAsInt(view) - EnchantmentHelper.mcc$level(name, view) : 0;
        } catch (RuntimeException | LinkageError e) {
            failed(name, e);
            return 0;
        }
    }

    public static int level(LivingEntity entity, String name, int level) {
        if (!dev.modding.legacyconnector.core.LegacyMods.hasFamily("1.12.2")) return level;
        int delta = switch (name) {
            case "looting" -> change(Hooked.LOOTING, entity, name, EnchantmentHelper::getLootingModifier);
            case "knockback" -> change(Hooked.KNOCKBACK, entity, name, EnchantmentHelper::getKnockbackModifier);
            case "fire_aspect" -> change(Hooked.FIRE_ASPECT, entity, name, EnchantmentHelper::getFireAspectModifier);
            case "efficiency" -> change(Hooked.EFFICIENCY, entity, name, EnchantmentHelper::getEfficiencyModifier);
            default -> 0;
        };
        return Math.max(0, level + delta);
    }

    public static int lure(ItemStack rod, int level) {
        return Hooked.LURE ? Math.max(0, level + change(rod, "lure", EnchantmentHelper::getFishingSpeedBonus)) : level;
    }

    public static int fishingLuck(ItemStack rod, int luck) {
        return Hooked.LUCK ? (int) adjusted(luck, change(rod, "luck_of_the_sea", EnchantmentHelper::getFishingLuckBonus), 0) : luck;
    }

    private static int change(ItemStack rod, String name, ToIntFunction<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> getter) {
        try {
            var view = Stacks1122.view(rod);
            return getter.applyAsInt(view) - EnchantmentHelper.getEnchantmentLevel(
                    legacyconnector.v1_12_2.net.minecraft.enchantment.Enchantment.getEnchantmentByLocation(name), view);
        } catch (RuntimeException | LinkageError e) {
            failed(name, e);
            return 0;
        }
    }

    /** How long an entity burns: the mods' hooks can only shorten what the burning time attribute leaves. */
    public static int burning(LivingEntity entity, int ticks, int modern) {
        if (!Hooked.BURNING || ticks <= 0) return modern;
        try {
            return EntityBridge1122.wrap(entity) instanceof EntityLivingBase view ? shorter(modern, EnchantmentProtection.getFireTimeForEntity(view, ticks)) : modern;
        } catch (RuntimeException | LinkageError e) {
            failed("fire_protection", e);
            return modern;
        }
    }

    static int shorter(int modern, int hooked) {
        return Math.max(0, Math.min(modern, hooked));
    }

    /** The explosion knockback resistance of an entity the blast pushes by {@code factor}. */
    public static double blastResistance(LivingEntity entity, double factor, double resistance) {
        if (!Hooked.BLAST || !(factor > 0.0)) return resistance;
        try {
            if (!(EntityBridge1122.wrap(entity) instanceof EntityLivingBase view)) return resistance;
            return stronger(resistance, factor, EnchantmentProtection.getBlastDamageReduction(view, factor));
        } catch (RuntimeException | LinkageError e) {
            failed("blast_protection", e);
            return resistance;
        }
    }

    /** The game multiplies the push by (1 - resistance): the resistance that leaves {@code left} of {@code factor}, if it is more than the modern one. */
    static double stronger(double resistance, double factor, double left) {
        return Math.max(resistance, Math.min(1.0, 1.0 - left / factor));
    }

    private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();

    private static void failed(String what, Throwable e) {
        if (FAILED.add(what)) LoggerFactory.getLogger("LegacyConnector/Enchantments").warn("1.12.2 mods' code in the {} level failed (told once)", what, e);
    }
}
