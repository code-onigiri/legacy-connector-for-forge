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
public class FMLControlledNamespacedRegistry<I extends IForgeRegistryEntry<I>> implements IForgeRegistry<I> {
    private final IForgeRegistry<I> registry;

    public FMLControlledNamespacedRegistry(IForgeRegistry<I> registry) {
        this.registry = registry;
    }

    public ResourceLocation getNameForObject(I value) {
        if (value == null) return null;
        ResourceLocation key = registry.getKey(value);
        return key != null ? key : value.getRegistryName();
    }

    /** The 1.8 registry's erased lookups ({@code RegistryNamespaced<K, V>}: Object in, Object out). */
    @SuppressWarnings("unchecked")
    public ResourceLocation getNameForObject(Object value) {
        return getNameForObject((I) value);
    }

    public Object getObject(Object name) {
        return name instanceof ResourceLocation r ? registry.getValue(r) : name instanceof String s ? registry.getValue(new ResourceLocation(s)) : null;
    }

    public boolean containsKey(Object name) {
        return name instanceof ResourceLocation r ? registry.containsKey(r) : name instanceof String s && registry.containsKey(new ResourceLocation(s));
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

    /** 1.9 and 1.10 registries were also the forge registry: the calls go to the wrapped one. */
    @Override
    public void register(I value) {
        registry.register(value);
    }

    @SafeVarargs
    @Override
    public final void registerAll(I... values) {
        registry.registerAll(values);
    }

    @Override
    public java.util.List<I> getValues() {
        return registry.getValues();
    }

    @Override
    public java.util.Set<java.util.Map.Entry<ResourceLocation, I>> getEntries() {
        return registry.getEntries();
    }

    @Override
    public Iterator<I> iterator() {
        return registry.getValues().iterator();
    }
}
