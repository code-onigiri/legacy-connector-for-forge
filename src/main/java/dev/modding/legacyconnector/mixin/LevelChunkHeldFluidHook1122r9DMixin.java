package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.FluidState;
import dev.modding.legacyconnector.v1_12_2.bridge.HeldFluids1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Fluids held by blocks without a waterlogged state ({@link HeldFluids1122}: the water 1.12.2 fluid-in-block code keeps in doors): the chunk
 * keeps them and answers them as the fluid of their position, so {@code Level.getFluidState} and everything built on it (fluid ticks and
 * spreading, swimming, drowning, fog, the water a broken block leaves) sees them. A changed block drops or ticks its fluid. Feature mixin of the
 * held-fluid bridge (not a coremod site): free while nothing is held ({@code HeldFluids1122.any()} false, or a null map in this chunk); no
 * callback object is made on these hot paths.
 * <p>Priority 1100: Lithium overwrites {@code getFluidState(III)} (priority 1000), and Mixin refuses an injector of the same priority into a method another
 * mixin merged, whatever its {@code require}; the whole mixin then fails to apply.
 */
@Mixin(value = LevelChunk.class, priority = 1100)
public abstract class LevelChunkHeldFluidHook1122r9DMixin implements HeldFluids1122.Holder {
    /** Position to held source fluid, replaced (never changed) once published; null when the chunk holds none. */
    @Unique
    private volatile Long2ObjectMap<FluidState> legacyconnector$heldFluidMap;

    @Override
    public Long2ObjectMap<FluidState> legacyconnector$heldFluids() {
        return legacyconnector$heldFluidMap;
    }

    @Override
    public void legacyconnector$heldFluids(Long2ObjectMap<FluidState> map) {
        legacyconnector$heldFluidMap = map;
    }

    /** The fluid at a position: a block without one of its own answers the fluid it holds. */
    @ModifyReturnValue(method = "getFluidState(III)Lnet/minecraft/world/level/material/FluidState;", at = @At("RETURN"), require = 0)
    private FluidState legacyconnector$heldFluidRead(FluidState own, int x, int y, int z) {
        if (!HeldFluids1122.any()) return own;
        Long2ObjectMap<FluidState> map = legacyconnector$heldFluidMap;
        if (map == null || own != null && !own.isEmpty()) return own;
        FluidState held = map.get(BlockPos.asLong(x, y, z));
        return held != null ? held : own;
    }

    /** A block replaced at a position holding a fluid drops it; a new state of the same block ticks it. The answer (the old state) is kept. */
    @ModifyReturnValue(method = "setBlockState(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;",
            at = @At("RETURN"), require = 0)
    private BlockState legacyconnector$heldFluidBlockChanged(BlockState old, BlockPos pos, BlockState state, boolean moving) {
        if (legacyconnector$heldFluidMap != null) HeldFluids1122.blockChanged((LevelChunk) (Object) this, pos, state, old);
        return old;
    }
}
