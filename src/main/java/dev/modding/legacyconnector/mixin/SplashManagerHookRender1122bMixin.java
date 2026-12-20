package dev.modding.legacyconnector.mixin;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.resources.SplashManager;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.client.CoremodSitesRender1122b;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Coremod hook site (generic, {@code CoremodSitesRender1122b.SPLASHES}): 1.12.2 coremods hooked {@code GuiMainMenu}'s constructor to add splashes to the
 * list it read. 1.21 keeps the list in {@code SplashManager} (the legacy shim's GuiMainMenu takes its splash from there). A no-op without such a hook.
 */
@CoremodHook
@Mixin(SplashManager.class)
public abstract class SplashManagerHookRender1122bMixin {
    @ModifyVariable(method = "apply(Ljava/util/List;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V",
            at = @At("HEAD"), argsOnly = true, require = 0)
    private List<String> legacyconnector$coremodSplashes(List<String> splashes) {
        if (!CoremodSitesRender1122b.SPLASHES.listed() || !CoremodSitesRender1122b.SPLASHES.active() || splashes == null) return splashes;
        List<String> list = new ArrayList<>(splashes);
        CoremodSitesRender1122b.fire(CoremodSitesRender1122b.SPLASHES, list);
        return list;
    }
}
