package legacyconnector.v1_12_2.net.minecraft.world.biome;

/** 1.12.2 vanilla biome class mods extend (its terrain and decoration are the modern game's in modern worlds). */
public class BiomeHell extends Biome {
    /** 1.8's {@code BiomeGenHell(int id)}: unnamed until the mod's setters name it. */
    public BiomeHell(int id) {
        this(new BiomeProperties("Unnamed"));
        mcc$claim(id);
    }

    public BiomeHell(BiomeProperties properties) {
        super(properties);
    }

    /** The nether's biome decoration is the modern game's. */
    @Override
    public void decorate(legacyconnector.v1_12_2.net.minecraft.world.World worldIn, java.util.Random rand, legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos pos) {
    }
}
