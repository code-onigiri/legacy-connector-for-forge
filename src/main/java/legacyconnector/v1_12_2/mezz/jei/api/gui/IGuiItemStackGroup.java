package legacyconnector.v1_12_2.mezz.jei.api.gui;

/** JEI 4 (Minecraft 1.12.2) API: the item slots. Legacy plugins run on the modern JEI through dev.modding.legacyconnector.compat.jei.Jei1122Bridge. */
public interface IGuiItemStackGroup extends IGuiIngredientGroup<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> {
    /** JEI 4 redeclared these with the item type, so mods call them by that descriptor. */
    @Override
    void set(int slotIndex, legacyconnector.v1_12_2.net.minecraft.item.ItemStack itemStack);

    @Override
    void set(int slotIndex, java.util.List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> itemStacks);

    /** JEI 2 and 3: the entry of a wrapper's {@code getInputs} or {@code getOutputs}, an item stack or a list of them. */
    default void setFromRecipe(int slotIndex, Object ingredients) {
        set(slotIndex, legacyconnector.v1_12_2.mezz.jei.Internal.getStackHelper().toItemStackList(ingredients));
    }
    default void setFromRecipe(int slotIndex, java.util.List ingredients) {
        setFromRecipe(slotIndex, (Object) ingredients);
    }
    default void set(int slotIndex, java.util.Collection<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> itemStacks) {
        set(slotIndex, (java.util.List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack>) (itemStacks == null ? null : new java.util.ArrayList<>(itemStacks)));
    }
}
