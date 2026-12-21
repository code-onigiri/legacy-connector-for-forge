package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesClientGui;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site of 1.7.10's creative inventory background (generic, {@link CoremodSitesClientGui#CREATIVE_BACKGROUND}): the background blit of
 * {@code renderBg}; a hook that ran stands in for it. No-op without such hooks.
 */
@CoremodHook
@Mixin(CreativeModeInventoryScreen.class)
public abstract class ClientGuiCreativeHookMixin {
    @Shadow
    private static CreativeModeTab selectedTab;
    @Shadow
    private EditBox searchBox;
    @Shadow(remap = false)
    @Final
    private List<net.minecraftforge.client.gui.CreativeTabsScreenPage> pages;
    @Shadow(remap = false)
    private net.minecraftforge.client.gui.CreativeTabsScreenPage currentPage;

    @WrapOperation(method = "renderBg(Lnet/minecraft/client/gui/GuiGraphics;FII)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIIII)V"), require = 0)
    private void legacyconnector$coremodCreativeBackground(GuiGraphics graphics, ResourceLocation texture, int x, int y, int u, int v, int w, int h,
            Operation<Void> original) {
        if (CoremodSitesClientGui.CREATIVE_BACKGROUND.listed()) {
            int page = pages == null || currentPage == null ? 0 : Math.max(0, pages.indexOf(currentPage));
            if (CoremodSitesClientGui.creativeBackground((CreativeModeInventoryScreen) (Object) this, graphics, selectedTab, texture, x, y, u, v, w, h,
                    searchBox, page)) return;
        }
        original.call(graphics, texture, x, y, u, v, w, h);
    }
}
