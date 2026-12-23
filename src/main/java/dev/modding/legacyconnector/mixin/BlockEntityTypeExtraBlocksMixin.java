package dev.modding.legacyconnector.mixin;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import dev.modding.legacyconnector.util.BlockEntityTypeExtras;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Blocks a block entity type accepts on top of its own (immutable) set; see {@link BlockEntityNullStateMixin}. */
@Mixin(BlockEntityType.class)
public abstract class BlockEntityTypeExtraBlocksMixin implements BlockEntityTypeExtras {
    @Unique
    private final Set<Block> legacyconnector$extraBlocks = ConcurrentHashMap.newKeySet();

    @Override
    public void legacyconnector$addValidBlock(Block block) {
        legacyconnector$extraBlocks.add(block);
    }

    @Override
    public boolean legacyconnector$addedBlock(Block block) {
        return legacyconnector$extraBlocks.contains(block);
    }

    @Inject(method = "isValid", at = @At("RETURN"), cancellable = true, require = 0)
    private void legacyconnector$extraValid(BlockState state, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && !legacyconnector$extraBlocks.isEmpty() && legacyconnector$extraBlocks.contains(state.getBlock())) cir.setReturnValue(true);
    }
}
