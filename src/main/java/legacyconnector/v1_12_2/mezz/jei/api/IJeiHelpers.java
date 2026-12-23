package legacyconnector.v1_12_2.mezz.jei.api;

/** JEI 4 (Minecraft 1.12.2) API: helpers. Legacy plugins run on the modern JEI through dev.modding.legacyconnector.compat.jei.Jei1122Bridge. */
public interface IJeiHelpers {
    legacyconnector.v1_12_2.mezz.jei.api.IGuiHelper getGuiHelper();
    legacyconnector.v1_12_2.mezz.jei.api.recipe.IStackHelper getStackHelper();
    legacyconnector.v1_12_2.mezz.jei.api.ingredients.IIngredientBlacklist getIngredientBlacklist();
    legacyconnector.v1_12_2.mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper getRecipeTransferHandlerHelper();
    default legacyconnector.v1_12_2.mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper recipeTransferHandlerHelper() {
        return getRecipeTransferHandlerHelper();
    }
    legacyconnector.v1_12_2.mezz.jei.api.recipe.IVanillaRecipeFactory getVanillaRecipeFactory();
    /** JEI 3. */
    legacyconnector.v1_12_2.mezz.jei.api.IItemBlacklist getItemBlacklist();

    /** JEI 2 and 3. */
    default INbtIgnoreList getNbtIgnoreList() {
        return new INbtIgnoreList() {};
    }
    /** JEI 3. */
    ISubtypeRegistry getSubtypeRegistry();
    /** JEI 3. */
    default INbtRegistry getNbtRegistry() {
        ISubtypeRegistry subtypes = getSubtypeRegistry();
        return new INbtRegistry() {
            @Override
            public void useNbtForSubtypes(legacyconnector.v1_12_2.net.minecraft.item.Item... items) {
                subtypes.useNbtForSubtypes(items);
            }

            @Override
            public void registerNbtInterpreter(legacyconnector.v1_12_2.net.minecraft.item.Item item, INbtInterpreter interpreter) {
                subtypes.registerSubtypeInterpreter(item, stack -> stack.getTagCompound() == null ? null : interpreter.getSubtypeInfoFromNbt(stack.getTagCompound()));
            }

            @Override
            public String getSubtypeInfoFromNbt(legacyconnector.v1_12_2.net.minecraft.item.ItemStack stack) {
                return subtypes.getSubtypeInfo(stack);
            }
        };
    }
}
