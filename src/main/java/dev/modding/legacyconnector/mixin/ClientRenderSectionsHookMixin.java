package dev.modding.legacyconnector.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Coremod hook site of chunk sections marked for a rebuild (generic, {@link CoremodSitesRender#SECTIONS_DIRTY}): 1.7.10's RenderGlobal.markBlocksForUpdate
 * with the block range it received. {@code setBlockDirty(pos, boolean)} is 1.7.10's markBlockForUpdate (the block and one around it),
 * {@code setBlocksDirty} its markBlockRangeForRenderUpdate (the range and one around it). A no-op without such a hook.
 */
@CoremodHook
// Priority above the default 1000: a performance renderer may @Overwrite this method at the default priority, and Mixin refuses (a fatal
// error, the game does not start) an injector into a method another mixin of equal or higher priority merged; applied after it, the injector
// finds nothing in the replacement body (require = 0) and the hook simply does not run there.
@Mixin(value = LevelRenderer.class, priority = 1500)
public abstract class ClientRenderSectionsHookMixin {
    @Inject(method = "setBlockDirty(Lnet/minecraft/core/BlockPos;Z)V", at = @At("HEAD"), require = 0)
    private void legacyconnector$coremodBlockDirty(BlockPos pos, boolean mainThread, CallbackInfo ci) {
        if (CoremodSitesRender.SECTIONS_DIRTY.listed()) {
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            CoremodSitesRender.sectionsDirty(x - 1, y - 1, z - 1, x + 1, y + 1, z + 1);
        }
    }

    @Inject(method = "setBlocksDirty(IIIIII)V", at = @At("HEAD"), require = 0)
    private void legacyconnector$coremodBlocksDirty(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, CallbackInfo ci) {
        if (CoremodSitesRender.SECTIONS_DIRTY.listed()) CoremodSitesRender.sectionsDirty(minX - 1, minY - 1, minZ - 1, maxX + 1, maxY + 1, maxZ + 1);
    }
}
