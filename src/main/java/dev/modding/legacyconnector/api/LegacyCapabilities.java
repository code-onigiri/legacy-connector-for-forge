package dev.modding.legacyconnector.api;

import dev.modding.legacyconnector.api.internal.BuiltinAdapters;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Registrar for exposing legacy tile entities as Forge 1.20.1 capabilities. Passed to
 * {@link LegacyAddon#registerCapabilities(LegacyCapabilities)}.
 */
public interface LegacyCapabilities {
    @FunctionalInterface
    interface TileAdapter<T> {
        @Nullable T adapt(Object legacyTile, @Nullable Direction side, BlockEntity host);
    }

    /**
     * Provides {@code capability} for legacy tiles that are instances of the class {@code tileClassName}
     * of the legacy mod {@code modId}.
     */
    <T> void forTile(String modId, String tileClassName, Capability<T> capability, TileAdapter<T> adapter);

    /** Provides {@code capability} for every legacy tile entity for which the adapter returns non-null. */
    <T> void forAnyTile(Capability<T> capability, TileAdapter<T> adapter);

    TileAdapter<IItemHandler> INVENTORY_ITEMS = BuiltinAdapters::inventory1710;
    TileAdapter<IFluidHandler> FLUIDS_1710 = BuiltinAdapters::fluids1710;
    TileAdapter<IEnergyStorage> RF_ENERGY = BuiltinAdapters::rf1710;
    TileAdapter<IItemHandler> FORGE_ITEMS_1122 = BuiltinAdapters::items1122;
    TileAdapter<IFluidHandler> FORGE_FLUIDS_1122 = BuiltinAdapters::fluids1122;
    TileAdapter<IEnergyStorage> FORGE_ENERGY_1122 = BuiltinAdapters::energy1122;
    TileAdapter<IEnergyStorage> RF_ENERGY_1122 = BuiltinAdapters::rf1122;
}
