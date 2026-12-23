package legacyconnector.v1_12_2.net.minecraftforge.fml.common.registry;

import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;
import legacyconnector.v1_12_2.net.minecraftforge.registries.IForgeRegistry;
import legacyconnector.v1_12_2.net.minecraftforge.registries.IForgeRegistryEntry;
import legacyconnector.v1_12_2.net.minecraftforge.registries.RegistryBuilder;

/**
 * Forge 1.9 and 1.10 created a mod's own registry here (1.11 moved it to {@code RegistryBuilder}). The old callbacks have another shape than the 1.12 ones
 * (they took no registry manager); a mod that passes them gets a registry without callbacks, most pass null.
 */
public final class PersistentRegistryManager {
    private PersistentRegistryManager() {}

    public static <I extends IForgeRegistryEntry<I>> FMLControlledNamespacedRegistry<I> createRegistry(ResourceLocation registryName, Class<I> registryType,
            ResourceLocation defaultObjectKey, int minId, int maxId, boolean persist, IForgeRegistry.AddCallback<I> addCallback, IForgeRegistry.ClearCallback<I> clearCallback,
            IForgeRegistry.CreateCallback<I> createCallback) {
        RegistryBuilder<I> builder = new RegistryBuilder<I>().setName(registryName).setType(registryType).setIDRange(minId, maxId);
        if (defaultObjectKey != null) builder.setDefaultKey(defaultObjectKey);
        return new FMLControlledNamespacedRegistry<>(builder.create());
    }
}
