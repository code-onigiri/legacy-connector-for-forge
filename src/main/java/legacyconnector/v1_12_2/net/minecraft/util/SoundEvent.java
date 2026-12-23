package legacyconnector.v1_12_2.net.minecraft.util;

import legacyconnector.v1_12_2.net.minecraftforge.registries.IForgeRegistryEntry;

/** A named sound; vanilla ones are wrappers over the modern events. */
public class SoundEvent extends IForgeRegistryEntry.Impl<SoundEvent> {
    public static final legacyconnector.v1_12_2.net.minecraft.util.registry.RegistryNamespaced<ResourceLocation, SoundEvent> REGISTRY =
            dev.modding.legacyconnector.v1_12_2.bridge.Registries1122.view(dev.modding.legacyconnector.v1_12_2.bridge.Registries1122.SOUND_EVENTS, null);

    private final ResourceLocation soundName;
    /** The modern sound event, when it is a vanilla one. */
    public net.minecraft.sounds.SoundEvent mcc$modern;

    public SoundEvent(ResourceLocation soundName) {
        this.soundName = soundName;
    }

    /**
     * 1.9 to 1.11.2: {@code SoundEvent.registerSound(String)}, private in the game (mods reached it by reflection or an access transformer) to add
     * their sounds by name. Forge backed {@link #REGISTRY} with its sound registry, so the sound was a registered one: registered in the sound
     * registry here (the active mod's namespace when the name has none), read back through {@link #REGISTRY}; a name already there is left alone.
     */
    public static void registerSound(String soundNameIn) {
        ResourceLocation name = soundNameIn.indexOf(':') >= 0 ? new ResourceLocation(soundNameIn)
                : new ResourceLocation(IForgeRegistryEntry.Impl.mcc$activeModId(), soundNameIn);
        var registry = dev.modding.legacyconnector.v1_12_2.bridge.Registries1122.SOUND_EVENTS;
        if (registry.containsKey(name)) return;
        SoundEvent sound = new SoundEvent(name);
        sound.setRegistryName(name);
        registry.register(sound);
    }

    public ResourceLocation getSoundName() {
        return soundName;
    }

    /**
     * The modern event to play: the vanilla one, or for a mod sound an unregistered event of the mod's (modern) namespace, sent
     * to clients by name (the client plays it from the mod's sounds.json).
     */
    public net.minecraft.sounds.SoundEvent mcc$event() {
        var m = mcc$modern;
        if (m != null) return m;
        ResourceLocation name = getRegistryName() != null ? getRegistryName() : soundName;
        if (name == null) return null;
        var id = net.minecraft.resources.ResourceLocation.tryBuild(dev.modding.legacyconnector.core.Ids.modernModId(name.getNamespace()),
                name.getPath().toLowerCase(java.util.Locale.ROOT));
        if (id == null) return null;
        var registered = net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.get(id);
        m = registered != null ? registered : net.minecraft.sounds.SoundEvent.createVariableRangeEvent(id);
        mcc$modern = m;
        return m;
    }
}
