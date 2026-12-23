package dev.modding.legacyconnector.mixin;

import java.util.Collection;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import dev.modding.legacyconnector.core.CreativeGaps;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** The creative screen fills its grid with the blank slots a legacy tab listed ({@link CreativeGaps}); tabs without any are untouched. */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeTabGapsMixin {
    @Shadow
    private static CreativeModeTab selectedTab;

    /** The second {@code addAll} of {@code selectTab} takes a category tab's stacks (the first loads a saved hotbar). */
    @ModifyArg(method = "selectTab(Lnet/minecraft/world/item/CreativeModeTab;)V", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/core/NonNullList;addAll(Ljava/util/Collection;)Z", ordinal = 1, remap = false))
    private Collection<ItemStack> legacyconnector$gapsOnSelect(Collection<ItemStack> shown) {
        return CreativeGaps.arrange(selectedTab, shown);
    }

    @ModifyArg(method = "refreshCurrentTabContents(Ljava/util/Collection;)V", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/core/NonNullList;addAll(Ljava/util/Collection;)Z", remap = false))
    private Collection<ItemStack> legacyconnector$gapsOnRefresh(Collection<ItemStack> shown) {
        return CreativeGaps.arrange(selectedTab, shown);
    }
}
