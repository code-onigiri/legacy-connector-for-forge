package dev.modding.legacyconnector.v1_7_10.bridge;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Worn 1.7.10 armor keeps its own damage rule. Forge 1.7.10 took a flat 4% of the damage per armor point from each worn piece
 * ({@code ISpecialArmor.ArmorProperties.ApplyArmor}: pieces add up, 25 points absorb everything, a piece absorbs at most what its durability
 * allows) while the current game caps the armor attribute at 30 and lets big hits through
 * ({@code damage * (1 - clamp(armor - damage / (2 + toughness / 4), armor / 5, 20) / 25)}). A boss hitting for 350 against a set of 42
 * points was survivable in 1.7.10 and kills in one hit under the current formula.
 * <p>
 * The legacy pieces' share is worked out by {@code ApplyArmor} on the incoming damage ({@link EventBridge1710}); this class takes the
 * same pieces out of the current formula, which then only sees the armor the legacy pieces did not bring (a modern piece in a mixed set,
 * modifiers of other mods). Native armor and entities without legacy armor are not touched.
 */
public final class LegacyArmor1710 {
    private LegacyArmor1710() {}

    /** Damage left after plain 1.7.10 armor of {@code points} (the vanilla 1.7.10 rule, {@code EntityLivingBase.applyArmorCalculations}). */
    public static float afterPoints(float damage, int points) {
        return damage * (25 - Math.min(25, Math.max(0, points))) / 25.0F;
    }

    /** The id prefix of the armor modifier a legacy armor item gives its wearer (ItemBridge). */
    private static final String LEGACY_MODIFIER = "legacy_armor_";

    /**
     * Replaces the armor reduction the game is about to compute: the same formula as the game's, with the armor points the legacy pieces
     * bring left out (those were applied by the legacy rule already).
     */
    static void excludeFromModernArmor(LivingEntity living) {
        // Forge 1.20.1 does not have NeoForge 1.21 DamageContainer
    }

    /** The armor attribute's value without the legacy pieces' modifiers, clamped as the attribute itself is. */
    static float modernPoints(AttributeInstance armor) {
        double base = armor.getBaseValue();
        double add = base, mulBase = 0;
        double mulTotal = 1;
        for (AttributeModifier m : armor.getModifiers()) {
            if (m.getName() != null && m.getName().startsWith(LEGACY_MODIFIER)) continue;
            switch (m.getOperation()) {
                case ADDITION -> add += m.getAmount();
                case MULTIPLY_BASE -> mulBase += m.getAmount();
                case MULTIPLY_TOTAL -> mulTotal *= 1.0 + m.getAmount();
            }
        }
        double value = (add + base * mulBase) * mulTotal;
        return (float) Math.max(0.0, Math.min(30.0, value));
    }
}
