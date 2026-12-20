/**
 * CoFH's RF API as 1.9-1.11 mods shaded it ({@code cofh.api.energy} with {@code EnumFacing} sides; 1.12's Redstone Flux library moved the
 * same interfaces to {@code cofh.redstoneflux.api}). Each type here extends its Redstone Flux counterpart with the same methods, so a tile or
 * item implementing the old names is exposed as NeoForge energy by the same adapter (bridge/EnergyBridge1122).
 */
package legacyconnector.v1_12_2.cofh.api.energy;
