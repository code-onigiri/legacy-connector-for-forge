package dev.modding.legacyconnector.compat.tinkers;

/**
 * Compat label, keyed by mod id {@code tconstruct}: the one mapping between the material stats of Tinkers' Construct 1.12.2 and those of 1.7.10.
 * The 1.7.10 numbers are what counts; the 1.12.2 ones are a view of them. {@link #to1710} maps an add-on's 1.12.2 material, {@link #to1122} is the
 * same formula backwards, so that a 1.12.2 tool class can build with a 1.7.10 material. Every material uses this formula, none has numbers of its own.
 * <ul>
 * <li>head: durability and harvest level are the same number, mining speed is in hundredths in 1.7.10 (iron 600 is 6.0), attack is half of
 *     1.12.2's (iron 2 is 4.0);</li>
 * <li>handle: 1.7.10 only multiplies the durability of the heads, 1.12.2 multiplies it and then adds to it. The added part counts as a share of a
 *     {@value #HANDLE_REFERENCE} durability head (about iron). Backwards the handle multiplies and adds nothing, so the durability comes out as
 *     1.7.10 has it for a head of any size;</li>
 * <li>extra (bindings and the like): only added durability in 1.12.2 and the handle number in 1.7.10, with the same share;</li>
 * <li>bow: 1.12.2's draw speed and range are factors, 1.7.10 has the ticks to draw and the speed of the shot. Wood is 1 and 1 in the one and
 *     {@value #WOOD_DRAW} ticks and {@value #WOOD_SHOT} in the other, which is also the shot speed 1.12.2 multiplies its range with;</li>
 * <li>arrow head: 1.12.2 has no weight or fragility, every material that makes a head makes an arrow. They fly and break like 1.7.10's iron ones.</li>
 * </ul>
 */
final class TinkersStats1710 {
    static final int HANDLE_REFERENCE = 200;
    static final int WOOD_DRAW = 18;
    static final float WOOD_SHOT = 3.0F, ARROW_MASS = 3.3F, ARROW_FRAGILITY = 0.8F;
    private static final float MIN_HANDLE = 0.1F;
    private static final float MAX_HANDLE = 2.5F;

    private TinkersStats1710() {}

    /** A 1.7.10 tool material's numbers, as {@code ToolMaterial} holds them. */
    record Stats1710(int harvestLevel, int durability, int miningSpeed, int attack, float handleModifier) {}

    /** The numbers of 1.12.2's {@code HeadMaterialStats}, {@code HandleMaterialStats} and {@code ExtraMaterialStats}. */
    record Stats1122(int harvestLevel, int durability, float miningSpeed, float attack, float handleModifier, int handleDurability, int extraDurability) {}

    /** The ticks to draw a 1.7.10 bow of a 1.12.2 material's limbs. */
    static int bowDraw(float drawSpeed) {
        return Math.max(1, Math.round(WOOD_DRAW / Math.max(0.01F, drawSpeed)));
    }

    /** The speed of a shot from it. */
    static float bowShot(float range) {
        return Math.max(0.1F, WOOD_SHOT * range);
    }

    static Stats1710 to1710(Stats1122 s) {
        return new Stats1710(s.harvestLevel(), Math.max(1, s.durability()), Math.max(1, Math.round(s.miningSpeed() * 100.0F)),
                Math.max(0, Math.round(s.attack() / 2.0F)), handle(s.handleModifier(), s.handleDurability()));
    }

    static Stats1122 to1122(Stats1710 s) {
        return new Stats1122(s.harvestLevel(), s.durability(), s.miningSpeed() / 100.0F, s.attack() * 2.0F, s.handleModifier(), 0,
                Math.round((s.handleModifier() - 1.0F) * HANDLE_REFERENCE));
    }

    /** The 1.7.10 handle modifier of a 1.12.2 handle. */
    static float handle(float modifier, int durability) {
        return Math.max(MIN_HANDLE, Math.min(MAX_HANDLE, modifier + (float) durability / HANDLE_REFERENCE));
    }

    /** The 1.7.10 handle modifier of a 1.12.2 material that has no handle stats, only extra ones. */
    static float extra(int durability) {
        return handle(1.0F, durability);
    }
}
