package dev.modding.legacyconnector.mixin;

import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(net.minecraft.world.item.ItemStack.class)
public abstract class ItemStackView1710Mixin implements ItemStack.ViewHolder {
    @Unique private ItemStack legacyconnector$view1710;

    @Override
    public ItemStack legacyconnector$getView1710() {
        return legacyconnector$view1710;
    }

    @Override
    public void legacyconnector$setView1710(ItemStack view) {
        legacyconnector$view1710 = view;
    }
}
