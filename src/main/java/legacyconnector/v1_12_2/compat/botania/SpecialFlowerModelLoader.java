package legacyconnector.v1_12_2.compat.botania;

import legacyconnector.v1_12_2.net.minecraft.client.resources.IResourceManager;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;
import legacyconnector.v1_12_2.net.minecraftforge.client.model.ICustomModelLoader;
import legacyconnector.v1_12_2.net.minecraftforge.client.model.IModel;

/** 1.12.2's loader of the flower block's model: the hosted 1.7.10 block has no model to load. */
public final class SpecialFlowerModelLoader implements ICustomModelLoader {
    public static final SpecialFlowerModelLoader INSTANCE = new SpecialFlowerModelLoader();

    @Override
    public boolean accepts(ResourceLocation modelLocation) {
        return false;
    }

    @Override
    public IModel loadModel(ResourceLocation modelLocation) {
        return null;
    }

    @Override
    public void onResourceManagerReload(IResourceManager manager) {
    }
}
