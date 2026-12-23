package dev.modding.legacyconnector.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EnchantmentTableBlock;
import net.minecraft.world.level.block.state.BlockState;
import dev.modding.legacyconnector.core.LegacyMods;
import dev.modding.legacyconnector.v1_12_2.gui.EnchantingTable1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The game's enchanting table opens 1.12.2's container when a mod's mixin extends that container (see {@link EnchantingTable1122}). */
@Mixin(EnchantmentTableBlock.class)
public abstract class EnchantingTableMenu1122Mixin {
    @Inject(method = "getMenuProvider", at = @At("RETURN"), cancellable = true, require = 0)
    private void legacyconnector$table(BlockState state, Level level, BlockPos pos, CallbackInfoReturnable<MenuProvider> cir) {
        if (!state.is(Blocks.ENCHANTING_TABLE) || !LegacyMods.hasFamily("1.12.2")) return;
        MenuProvider own = EnchantingTable1122.provider(cir.getReturnValue(), level, pos);
        if (own != cir.getReturnValue()) cir.setReturnValue(own);
    }
}
