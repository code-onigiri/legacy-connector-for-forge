package dev.modding.legacyconnector.core.scripts;

import java.util.Set;

/**
 * Block and fluid properties legacy scripts set (CraftTweaker's {@code <item>.hardness = x}, {@code <liquid:x>.definition.temperature = t},
 * {@code density}, {@code viscosity}). CraftTweaker set them on the live block and fluid objects after registration, which the mods' own
 * code then read; here they are set the same way on the layer's legacy objects, and only for blocks and fluids the layer hosts: those
 * hosts read the legacy value whenever the game asks ({@code Legacy1122BlockCore}/{@code LegacyBlockCore} for the dig speed once a script
 * set the hardness, the legacy fluid types for temperature, density and viscosity). A vanilla or native mod's block or fluid type keeps
 * what it was built with: the caller reports that as a loss.
 */
public final class ScriptLegacyProperties {
    /** The fluid properties a legacy fluid type reads from its legacy fluid. */
    public static final Set<String> FLUID = Set.of("temperature", "density", "viscosity");

    private ScriptLegacyProperties() {}

    private static String full(String name) {
        return name.indexOf(':') < 0 ? "minecraft:" + name : name;
    }

    private static legacyconnector.v1_12_2.net.minecraft.block.Block block1122(String name) {
        var item = legacyconnector.v1_12_2.net.minecraft.item.Item.getByNameOrId(full(name));
        var block = item == null ? null : legacyconnector.v1_12_2.net.minecraft.block.Block.getBlockFromItem(item);
        if (block == null || !(block.mcc$modern instanceof dev.modding.legacyconnector.v1_12_2.adapter.Legacy1122BlockHostBase))
            block = legacyconnector.v1_12_2.net.minecraft.block.Block.getBlockFromName(full(name));
        return block != null && block.mcc$modern instanceof dev.modding.legacyconnector.v1_12_2.adapter.Legacy1122BlockHostBase ? block : null;
    }

    private static legacyconnector.v1_7_10.net.minecraft.block.Block block1710(String name) {
        var item = dev.modding.legacyconnector.v1_7_10.bridge.ItemBridge.byName(full(name));
        var block = item == null ? null : legacyconnector.v1_7_10.net.minecraft.block.Block.getBlockFromItem(item);
        if (block == null || !(block.mcc$modern instanceof dev.modding.legacyconnector.v1_7_10.adapter.LegacyBlockHostBase))
            block = legacyconnector.v1_7_10.net.minecraft.block.Block.getBlockFromName(full(name));
        return block != null && block.mcc$modern instanceof dev.modding.legacyconnector.v1_7_10.adapter.LegacyBlockHostBase ? block : null;
    }

    /** Whether the script item names a block of that version the layer hosts (a legacy mod's block). */
    public static boolean hostedBlock(String version, String name) {
        try {
            if (version.startsWith("1.12")) return block1122(name) != null;
            if (version.startsWith("1.7")) return block1710(name) != null;
        } catch (RuntimeException | LinkageError e) {
            // no legacy registry of that version
        }
        return false;
    }

    /** Sets a hosted legacy block's hardness, as the legacy {@code setHardness}; false when the layer hosts no such block. */
    public static boolean setHardness(String version, String name, float hardness) {
        try {
            if (version.startsWith("1.12")) {
                var block = block1122(name);
                if (block == null) return false;
                block.setHardness(hardness);
                dev.modding.legacyconnector.v1_12_2.adapter.Legacy1122BlockCore.SCRIPT_HARDNESS.add(block);
                return true;
            }
            if (version.startsWith("1.7")) {
                var block = block1710(name);
                if (block == null) return false;
                block.setHardness(hardness);
                dev.modding.legacyconnector.v1_7_10.adapter.LegacyBlockCore.SCRIPT_HARDNESS.add(block);
                return true;
            }
        } catch (RuntimeException | LinkageError e) {
            // no legacy registry of that version
        }
        return false;
    }

    private static legacyconnector.v1_12_2.net.minecraftforge.fluids.Fluid fluid1122(String liquid) {
        var fluid = legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidRegistry.getFluid(liquid);
        var modern = fluid == null ? null : dev.modding.legacyconnector.v1_12_2.bridge.FluidBridge1122.modernOf(fluid);
        return modern != null && dev.modding.legacyconnector.v1_12_2.bridge.FluidBridge1122.isHostedType(modern.getFluidType()) ? fluid : null;
    }

    private static legacyconnector.v1_7_10.net.minecraftforge.fluids.Fluid fluid1710(String liquid) {
        var fluid = legacyconnector.v1_7_10.net.minecraftforge.fluids.FluidRegistry.getFluid(liquid);
        var modern = fluid == null ? null : dev.modding.legacyconnector.v1_7_10.bridge.FluidBridge.modernOf(fluid);
        return modern != null && dev.modding.legacyconnector.v1_7_10.bridge.FluidBridge.isHostedType(modern.getFluidType()) ? fluid : null;
    }

    /** Whether the liquid is a fluid of that version the layer hosts (a legacy mod's fluid with the layer's fluid type). */
    public static boolean hostedFluid(String version, String liquid) {
        try {
            if (version.startsWith("1.12")) return fluid1122(liquid) != null;
            if (version.startsWith("1.7")) return fluid1710(liquid) != null;
        } catch (RuntimeException | LinkageError e) {
            // no legacy registry of that version
        }
        return false;
    }

    /** Sets a hosted legacy fluid's {@link #FLUID} property; false when the layer hosts no such fluid. */
    public static boolean setFluid(String version, String liquid, String property, int value) {
        try {
            if (version.startsWith("1.12")) {
                var fluid = fluid1122(liquid);
                if (fluid == null) return false;
                switch (property) {
                    case "temperature" -> fluid.setTemperature(value);
                    case "density" -> fluid.setDensity(value);
                    case "viscosity" -> fluid.setViscosity(value);
                    default -> {
                        return false;
                    }
                }
                return true;
            }
            if (version.startsWith("1.7")) {
                var fluid = fluid1710(liquid);
                if (fluid == null) return false;
                switch (property) {
                    case "temperature" -> fluid.setTemperature(value);
                    case "density" -> fluid.setDensity(value);
                    case "viscosity" -> fluid.setViscosity(value);
                    default -> {
                        return false;
                    }
                }
                return true;
            }
        } catch (RuntimeException | LinkageError e) {
            // no legacy registry of that version
        }
        return false;
    }
}
