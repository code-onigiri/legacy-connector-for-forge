package legacyconnector.v1_12_2.net.minecraft.world.biome;

/** 1.12.2 vanilla biome class mods extend (its terrain and decoration are the modern game's in modern worlds). */
public class BiomeEnd extends Biome {
    /** 1.8's {@code BiomeGenEnd(int id)}: unnamed until the mod's setters name it. */
    public BiomeEnd(int id) {
        this(new BiomeProperties("Unnamed"));
        mcc$claim(id);
    }

    public BiomeEnd(BiomeProperties properties) {
        super(properties);
    }
}
