package legacyconnector.v1_12_2.net.minecraft.util;

public enum SoundCategory {
    MASTER("master"), MUSIC("music"), RECORDS("record"), WEATHER("weather"), BLOCKS("block"), HOSTILE("hostile"),
    NEUTRAL("neutral"), PLAYERS("player"), AMBIENT("ambient"), VOICE("voice");

    private final String name;

    /** Vanilla's name -> category map, by its own name: coremods and mods that add a category reach it by reflection. */
    private static final java.util.Map<String, SoundCategory> SOUND_CATEGORIES = new java.util.LinkedHashMap<>();
    static {
        for (SoundCategory c : values()) SOUND_CATEGORIES.put(c.name, c);
    }

    SoundCategory(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }

    /** The modern source (same constants in the same order). */
    public net.minecraft.sounds.SoundSource mcc$modern() {
        net.minecraft.sounds.SoundSource[] modern = net.minecraft.sounds.SoundSource.values();
        // a category a mod added (EnumHelper) has no modern source of its own: it plays as master
        return ordinal() < modern.length ? modern[ordinal()] : net.minecraft.sounds.SoundSource.MASTER;
    }

    public static SoundCategory mcc$of(net.minecraft.sounds.SoundSource source) {
        return values()[source.ordinal()];
    }

    public static SoundCategory getByName(String name) {
        SoundCategory known = SOUND_CATEGORIES.get(name);
        if (known != null) return known;
        for (SoundCategory c : values()) if (c.name.equals(name)) return c;
        return null;
    }


    public static java.util.Set<String> getSoundCategoryNames() {
        java.util.Set<String> names = new java.util.LinkedHashSet<>(SOUND_CATEGORIES.keySet());
        for (SoundCategory c : values()) names.add(c.getName());
        return names;
    }
}
