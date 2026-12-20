// Forestry 4.x internal class that add-ons (Magic Bees) extend or call; re-implemented for the Forestry bridge (compat/forestry).
package legacyconnector.v1_7_10.forestry.apiculture.genetics;

import legacyconnector.v1_7_10.forestry.api.apiculture.BeeManager;
import legacyconnector.v1_7_10.forestry.api.apiculture.IAlleleBeeSpecies;
import legacyconnector.v1_7_10.forestry.api.apiculture.IBee;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;

/** Forestry 4's bee genome helpers that add-ons call statically. */
public final class BeeGenome {
    private BeeGenome() {}

    /** The primary species of a bee stack, or null when the stack is no bee. */
    public static IAlleleBeeSpecies getSpecies(ItemStack stack) {
        if (stack == null || BeeManager.beeRoot == null || !BeeManager.beeRoot.isMember(stack)) return null;
        Object member = BeeManager.beeRoot.getMember(stack);
        if (!(member instanceof IBee bee) || bee.getGenome() == null) return null;
        return bee.getGenome().getPrimary();
    }
}
