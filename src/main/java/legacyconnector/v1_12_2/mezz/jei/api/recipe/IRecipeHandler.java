package legacyconnector.v1_12_2.mezz.jei.api.recipe;

/** JEI 3 API: maps a mod's own recipe class to a category and a wrapper (JEI 4 replaced it with handleRecipes). Legacy plugins run on the modern JEI through dev.modding.legacyconnector.compat.jei.Jei1122Bridge. */
public interface IRecipeHandler<T> {
    Class<T> getRecipeClass();
    /** JEI 2 (Minecraft 1.8.9): one category for all recipes of the handler. */
    default String getRecipeCategoryUid() {
        return null;
    }
    default String getRecipeCategoryUid(T recipe) {
        return getRecipeCategoryUid();
    }
    IRecipeWrapper getRecipeWrapper(T recipe);
    boolean isRecipeValid(T recipe);
}
