package dev.modding.legacyconnector.mixin;

import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesModern1122b;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Coremod hook site (generic, {@code CoremodSitesModern1122b.BOOK_SUB_ITEMS}): 1.12.2 coremods list the enchanted books a creative tab shows
 * ({@code ItemEnchantedBook.getSubItems}; 1.21's {@code CreativeModeTabs} generators: all levels for the search tab, the highest levels for the tab
 * itself). The hooks' books replace the game's when they list any. A no-op without such a hook.
 */
@CoremodHook
@Mixin(CreativeModeTabs.class)
public abstract class CreativeModeTabsBooksHookModern1122bMixin {
    @Inject(method = "generateEnchantmentBookTypesOnlyMaxLevel", at = @At("HEAD"), cancellable = true, require = 0)
    private static void legacyconnector$coremodModernBooksMaxLevel(CreativeModeTab.Output output, HolderLookup<Enchantment> enchantments,
            Set<EnchantmentCategory> categories, CreativeModeTab.TabVisibility visibility, CallbackInfo ci) {
        if (CoremodSitesModern1122b.BOOK_SUB_ITEMS.listed() && CoremodSitesModern1122b.enchantedBooks(output, visibility, false)) ci.cancel();
    }

    @Inject(method = "generateEnchantmentBookTypesAllLevels", at = @At("HEAD"), cancellable = true, require = 0)
    private static void legacyconnector$coremodModernBooksAllLevels(CreativeModeTab.Output output, HolderLookup<Enchantment> enchantments,
            Set<EnchantmentCategory> categories, CreativeModeTab.TabVisibility visibility, CallbackInfo ci) {
        if (CoremodSitesModern1122b.BOOK_SUB_ITEMS.listed() && CoremodSitesModern1122b.enchantedBooks(output, visibility, true)) ci.cancel();
    }
}
