// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.fuels;

import java.util.HashMap;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraftforge.fluids.Fluid;

/** Mods put their fuels into these maps; the bridge turns them into Forestry 1.21's fuel data maps when the data pack is built. */
public class FuelManager {
    public static HashMap<ItemStack, FermenterFuel> fermenterFuel = new HashMap<>();
    public static HashMap<ItemStack, MoistenerFuel> moistenerResource = new HashMap<>();
    public static HashMap<ItemStack, RainSubstrate> rainSubstrate = new HashMap<>();
    public static HashMap<Fluid, EngineBronzeFuel> bronzeEngineFuel = new HashMap<>();
    public static HashMap<ItemStack, EngineCopperFuel> copperEngineFuel = new HashMap<>();
    public static HashMap<Fluid, GeneratorFuel> generatorFuel = new HashMap<>();
}
