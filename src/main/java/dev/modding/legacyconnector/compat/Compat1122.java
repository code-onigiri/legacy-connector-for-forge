package dev.modding.legacyconnector.compat;

import dev.modding.legacyconnector.compat.tinkers.FoundryClientApi1122;
import dev.modding.legacyconnector.compat.tinkers.FoundryFluids1122;
import dev.modding.legacyconnector.compat.tinkers.FoundryTinkers1122;

/** Registration points for narrowly scoped 1.12.2 native-mod adapters. */
public final class Compat1122 {
    private Compat1122() {}

    public static void register() {
        FoundryTinkers1122.register();
        dev.modding.legacyconnector.compat.invtweaks.InvTweaksContainers.register(); // members its coremod adds to vanilla containers
        dev.modding.legacyconnector.compat.endercore.EnderCoreElytra1122.register();
        // Fluidlogged API bridge: the held-fluid store for blocks without a waterlogged state (doors), both sides; only when the library is bridged
        dev.modding.legacyconnector.v1_12_2.compat.fluidlogged.FluidloggedBridge1122.install();
        // Fluidlogged API bridge: waterlogged states of hosted fluidloggable blocks draw their dry models (client only)
        if (net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient()) dev.modding.legacyconnector.v1_12_2.compat.fluidlogged.client.FluidloggableModels1122.register();
    }

    public static void beforePreInit() {
        FoundryFluids1122.bind();
        dev.modding.legacyconnector.compat.tinkers.Tinkers1122On1710.createFluidHolders();
        FoundryClientApi1122.initialize();
    }

    /** Generated server data of the native-mod adapters (recipes and tags from the API libraries' add-on registrations). */
    public static void data(java.util.Map<String, java.util.function.Supplier<byte[]>> out) {
        dev.modding.legacyconnector.compat.farmersdelight.FarmersDelightNative1122.data(out);
    }

    /** After every legacy postInit, before the 1.12.2 fluids get modern fluids. */
    public static void beforeFluids() {
        dev.modding.legacyconnector.compat.tinkers.Tinkers1122On1710.bindFluidHolders();
    }

    /** After the 1.12.2 fluids got modern fluids (the end of the 1.12.2 afterPostInit). */
    public static void afterFluids() {
        dev.modding.legacyconnector.compat.tinkers.Tinkers1122On1710.copyRegistrations();
    }
}
