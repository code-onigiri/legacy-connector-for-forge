package legacyconnector.v1_12_2.mezz.jei.api;

/** JEI 4 (Minecraft 1.12.2) API: a mod's plugin. Legacy plugins run on the modern JEI through dev.modding.legacyconnector.compat.jei.Jei1122Bridge. */
public interface IModPlugin {
    default void registerItemSubtypes(legacyconnector.v1_12_2.mezz.jei.api.ISubtypeRegistry subtypeRegistry) {}
    default void registerIngredients(legacyconnector.v1_12_2.mezz.jei.api.IModIngredientRegistration registry) {}
    default void registerIngredients(legacyconnector.v1_12_2.mezz.jei.api.ingredients.IModIngredientRegistration registry) {}
    default void registerCategories(legacyconnector.v1_12_2.mezz.jei.api.recipe.IRecipeCategoryRegistration registry) {}
    default void register(legacyconnector.v1_12_2.mezz.jei.api.IModRegistry registry) {}
    /** JEI 2 (Minecraft 1.8.9): called before {@link #register}. */
    default void onJeiHelpersAvailable(IJeiHelpers jeiHelpers) {}
    default void onItemRegistryAvailable(IItemRegistry itemRegistry) {}
    /** JEI 2: called before {@link #onRuntimeAvailable}. */
    default void onRecipeRegistryAvailable(IRecipeRegistry recipeRegistry) {}
    default void onRuntimeAvailable(legacyconnector.v1_12_2.mezz.jei.api.IJeiRuntime jeiRuntime) {}
}
