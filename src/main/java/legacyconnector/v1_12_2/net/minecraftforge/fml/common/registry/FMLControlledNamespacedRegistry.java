package legacyconnector.v1_12_2.net.minecraftforge.fml.common.registry;

import java.util.Iterator;
import java.util.Set;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;
import legacyconnector.v1_12_2.net.minecraftforge.registries.IForgeRegistry;
import legacyconnector.v1_12_2.net.minecraftforge.registries.IForgeRegistryEntry;

/**
 * 1.11.2's registry view ({@code GameData.getItemRegistry()}, {@code getBlockRegistry()}), removed in 1.12: a read view over the 1.12
 * registry with the old lookup names. Registering through it is not kept (1.11 mods register through {@code GameRegistry.register}).
 */
public class FMLControlledNamespacedRegistry<I extends IForgeRegistryEntry<I>> implements Iterable<I> {
    private final IForgeRegistry<I> registry;

    public FMLControlledNamespacedRegistry(IForgeRegistry<I> registry) {
        this.registry = registry;
    }

    public ResourceLocation getNameForObject(I value) {
        return value == null ? null : registry.getKey(value);
    }

    public I getObject(ResourceLocation name) {
        return registry.getValue(name);
    }

    public I getValue(ResourceLocation name) {
        return registry.getValue(name);
    }

    public ResourceLocation getKey(I value) {
        return getNameForObject(value);
    }

    public boolean containsKey(ResourceLocation name) {
        return registry.containsKey(name);
    }

    public boolean containsValue(I value) {
        return registry.containsValue(value);
    }

    public Set<ResourceLocation> getKeys() {
        return registry.getKeys();
    }

    public Class<I> getRegistrySuperType() {
        return registry.getRegistrySuperType();
    }

    @Override
    public Iterator<I> iterator() {
        return registry.getValues().iterator();
    }
}
