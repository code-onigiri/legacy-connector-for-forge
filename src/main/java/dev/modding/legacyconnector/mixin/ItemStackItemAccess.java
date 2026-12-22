package dev.modding.legacyconnector.mixin;

import net.minecraft.core.Holder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Allows in-place subtype switching on a live 1.20.1 ItemStack view. */
@Mixin(ItemStack.class)
public interface ItemStackItemAccess {
    @Mutable
    @Accessor("item")
    void legacyconnector$setItem(Item item);

    @Mutable
    @Accessor(value = "delegate", remap = false)
    void legacyconnector$setDelegate(Holder.Reference<Item> delegate);
}
