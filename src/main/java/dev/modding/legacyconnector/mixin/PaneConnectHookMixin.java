package dev.modding.legacyconnector.mixin;

import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesMobs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Coremod hook site (generic, {@code CoremodSitesMobs.PANE_CONNECTS}): 1.7.10 coremods took over {@code BlockPane.canPaneConnectToBlock}. Its place is
 * the end of {@code IronBarsBlock.attachsTo} (panes and bars); a hook can only add connections. A no-op without such a hook.
 */
@CoremodHook
@Mixin(IronBarsBlock.class)
public abstract class PaneConnectHookMixin {
    @Inject(method = "attachsTo", at = @At("RETURN"), cancellable = true, require = 0)
    private void legacyconnector$coremodPaneConnects(BlockState other, boolean solidSide, CallbackInfoReturnable<Boolean> cir) {
        if (!CoremodSitesMobs.PANE_CONNECTS.listed() || cir.getReturnValueZ()) return;
        if (CoremodSitesMobs.paneConnects(((IronBarsBlock) (Object) this).defaultBlockState(), other)) cir.setReturnValue(true);
    }
}
