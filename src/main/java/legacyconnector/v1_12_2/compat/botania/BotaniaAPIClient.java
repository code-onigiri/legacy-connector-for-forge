package legacyconnector.v1_12_2.compat.botania;

import legacyconnector.v1_12_2.net.minecraft.client.renderer.block.model.ModelResourceLocation;

/**
 * 1.12.2's flower models. The hosted 1.7.10 flower block draws a flower from its icon ({@code flower_<name>}), so the texture of the add-on's
 * model is given that name ({@code compat.botania.FlowerTextures}).
 */
public final class BotaniaAPIClient {
    private BotaniaAPIClient() {}

    public static void registerSubtileModel(String name, ModelResourceLocation model) {
        registerSubtileModel(name, model, model);
    }

    public static void registerSubtileModel(String name, ModelResourceLocation model, ModelResourceLocation itemModel) {
        dev.modding.legacyconnector.compat.botania.FlowerTextures.register(name, model.getNamespace(), model.getPath());
    }

    public static void registerSubtileModel(Class<?> flower, ModelResourceLocation model) {
        registerSubtileModel(flower, model, model);
    }

    public static void registerSubtileModel(Class<?> flower, ModelResourceLocation model, ModelResourceLocation itemModel) {
        Object name = dev.modding.legacyconnector.core.crossversion.CrossReflect.callStatic("vazkii.botania.api.BotaniaAPI", "getSubTileStringMapping", flower);
        if (name != null) registerSubtileModel((String) name, model, itemModel);
    }
}
