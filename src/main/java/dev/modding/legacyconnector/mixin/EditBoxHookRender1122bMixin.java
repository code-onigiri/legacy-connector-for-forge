package dev.modding.legacyconnector.mixin;

import net.minecraft.client.gui.components.EditBox;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.client.CoremodSitesRender1122b;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Coremod hook site (generic, {@code CoremodSitesRender1122b.TEXT_FOCUS}): 1.12.2 coremods hooked the end of {@code GuiTextField.setFocused}, which every
 * text box of the game went through (mods suspend their key shortcuts while one is focused). 1.21's text boxes are {@code EditBox}es. A no-op without
 * such a hook.
 */
@CoremodHook
@Mixin(EditBox.class)
public abstract class EditBoxHookRender1122bMixin {
    @Inject(method = "setFocused", at = @At("TAIL"), require = 0)
    private void legacyconnector$coremodTextFocus(boolean focused, CallbackInfo ci) {
        if (CoremodSitesRender1122b.TEXT_FOCUS.listed()) CoremodSitesRender1122b.fire(CoremodSitesRender1122b.TEXT_FOCUS, focused);
    }
}
