package legacyconnector.v1_12_2.mezz.jei.api.recipe;

/** JEI 4 (Minecraft 1.12.2) API: one recipe as shown. Legacy plugins run on the modern JEI through dev.modding.legacyconnector.compat.jei.Jei1122Bridge. */
public interface IRecipeWrapper {
    /** Since JEI 3.11; a wrapper written before that answers the four lists below. */
    default void getIngredients(legacyconnector.v1_12_2.mezz.jei.api.ingredients.IIngredients ingredients) {
        var items = legacyconnector.v1_12_2.mezz.jei.Internal.getStackHelper();
        ingredients.setInputLists(legacyconnector.v1_12_2.net.minecraft.item.ItemStack.class, items.expandRecipeItemStackInputs(getInputs()));
        ingredients.setOutputLists(legacyconnector.v1_12_2.net.minecraft.item.ItemStack.class, items.expandRecipeItemStackInputs(getOutputs()));
        java.util.List<legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidStack> in = getFluidInputs(), out = getFluidOutputs();
        if (in != null && !in.isEmpty()) ingredients.setInputs(legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidStack.class, in);
        if (out != null && !out.isEmpty()) ingredients.setOutputs(legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidStack.class, out);
    }
    /** JEI 2 and 3: one entry per slot, an item stack or a list of them. */
    default java.util.List getInputs() {
        return java.util.Collections.emptyList();
    }
    default java.util.List getOutputs() {
        return java.util.Collections.emptyList();
    }
    default java.util.List<legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidStack> getFluidInputs() {
        return java.util.Collections.emptyList();
    }
    default java.util.List<legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidStack> getFluidOutputs() {
        return java.util.Collections.emptyList();
    }
    /** JEI 2. */
    default void drawInfo(legacyconnector.v1_12_2.net.minecraft.client.Minecraft minecraft, int recipeWidth, int recipeHeight) {}
    /** JEI 2 and 3: drawn before {@link #drawInfo}. */
    default void drawAnimations(legacyconnector.v1_12_2.net.minecraft.client.Minecraft minecraft, int recipeWidth, int recipeHeight) {}
    default void drawInfo(legacyconnector.v1_12_2.net.minecraft.client.Minecraft minecraft, int recipeWidth, int recipeHeight, int mouseX, int mouseY) {}
    default java.util.List<String> getTooltipStrings(int mouseX, int mouseY) {
        return java.util.Collections.emptyList();
    }
    default boolean handleClick(legacyconnector.v1_12_2.net.minecraft.client.Minecraft minecraft, int mouseX, int mouseY, int mouseButton) {
        return false;
    }
}
