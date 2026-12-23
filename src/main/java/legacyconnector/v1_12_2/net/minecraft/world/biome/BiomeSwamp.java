package legacyconnector.v1_12_2.net.minecraft.world.biome;

/** 1.12.2 vanilla biome class mods extend (its terrain and decoration are the modern game's in modern worlds). */
public class BiomeSwamp extends Biome {
    /** 1.8's {@code BiomeGenSwamp(int id)}: unnamed until the mod's setters name it. */
    public BiomeSwamp(int id) {
        this(new BiomeProperties("Unnamed"));
        mcc$claim(id);
    }

    public BiomeSwamp(BiomeProperties properties) {
        super(properties);
    }

    protected static final legacyconnector.v1_12_2.net.minecraft.world.gen.NoiseGeneratorPerlin GRASS_COLOR_NOISE = Biome.GRASS_COLOR_NOISE;
}
