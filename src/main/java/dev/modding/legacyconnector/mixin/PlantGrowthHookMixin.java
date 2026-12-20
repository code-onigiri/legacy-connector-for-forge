package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.state.BlockState;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesPlants;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Coremod hook sites (generic, {@code CoremodSitesPlants}): 1.7.10 coremods asked in the random tick of crops, stems, cocoa, nether wart, sugar cane and cactus
 * whether the plant may grow, and were told when it grew (AppleCore). The 1.21.1 ticks of these plants ask NeoForge's {@code canCropGrow} on every branch
 * that grows: the answer goes in there ({@code PlantLightHookMixin} lets ALLOW pass the light check of crops and stems), and the end of the tick
 * tells the hooks. A no-op without such a hook.
 */
@CoremodHook
@Mixin({CropBlock.class, StemBlock.class, CocoaBlock.class, NetherWartBlock.class, SugarCaneBlock.class, CactusBlock.class})
public abstract class PlantGrowthHookMixin {
    @Inject(method = "randomTick", at = @At("HEAD"), require = 0)
    private void legacyconnector$coremodPlantTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if (CoremodSitesPlants.any()) CoremodSitesPlants.begin((Block) (Object) this, state, level, pos, random);
    }

    @WrapOperation(method = "randomTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraftforge/common/ForgeHooks;canCropGrow(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)Z"),
            require = 0)
    private boolean legacyconnector$coremodPlantMayGrow(Level level, BlockPos pos, BlockState state, boolean def, Operation<Boolean> original) {
        if (!CoremodSitesPlants.any()) return original.call(level, pos, state, def);
        int may = CoremodSitesPlants.mayGrow(def);
        if (may < 0) return false;
        boolean grows = original.call(level, pos, state, may > 0);
        CoremodSitesPlants.grows(grows);
        return grows;
    }

    @Inject(method = "randomTick", at = @At("RETURN"), require = 0)
    private void legacyconnector$coremodPlantTickEnd(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if (CoremodSitesPlants.any()) CoremodSitesPlants.end();
    }
}
