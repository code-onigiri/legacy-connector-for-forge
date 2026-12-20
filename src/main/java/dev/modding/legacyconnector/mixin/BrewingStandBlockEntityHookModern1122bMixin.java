package dev.modding.legacyconnector.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesModern1122b;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Coremod hook site (generic, {@code CoremodSitesModern1122b.BREWING_STAND_LIMIT}): 1.12.2 coremods answer the brewing stand's stack limit
 * ({@code TileEntityBrewingStand.getInventoryStackLimit}, 1.21's {@code BrewingStandBlockEntity}, which keeps the container default: a limit of its own
 * is added that keeps that value without such a hook).
 */
@CoremodHook
@Mixin(BrewingStandBlockEntity.class)
public abstract class BrewingStandBlockEntityHookModern1122bMixin extends BaseContainerBlockEntity {
    private BrewingStandBlockEntityHookModern1122bMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public int getMaxStackSize() {
        return legacyconnector$coremodModernBrewingStandLimit(super.getMaxStackSize());
    }

    private static int legacyconnector$coremodModernBrewingStandLimit(int value) {
        return CoremodSitesModern1122b.BREWING_STAND_LIMIT.listed() ? CoremodSitesModern1122b.brewingStandLimit(value) : value;
    }
}
