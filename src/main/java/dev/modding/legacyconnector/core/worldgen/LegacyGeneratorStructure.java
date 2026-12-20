package dev.modding.legacyconnector.core.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * {@code legacyconnector:legacy_generator_structure}: what a legacy world generator ({@code IWorldGenerator}) builds in place, as a
 * modern structure, so {@code /locate structure} finds it ({@link LegacyGeneratorStructures}). The game never starts one: its starts are
 * added where the legacy generator actually built during decoration (one {@link LegacyMarkerPiece} with the built area), so generation
 * stays exactly the legacy one and only built structures are found.
 */
public final class LegacyGeneratorStructure extends Structure {
    public static final Codec<LegacyGeneratorStructure> CODEC = RecordCodecBuilder.create(i -> i.group(
            settingsCodec(i),
            Codec.STRING.fieldOf("generator").forGetter(s -> s.generator)).apply(i, LegacyGeneratorStructure::new));

    /** Set when the structure type is registered (LegacyConnector). */
    public static StructureType<LegacyGeneratorStructure> TYPE;

    private final String generator;

    public LegacyGeneratorStructure(StructureSettings settings, String generator) {
        super(settings);
        this.generator = generator;
    }

    /** The id of the legacy generator's feature ({@code <mod>:legacy_worldgen/<generator>}), or {@code class:<name>} for a structure class. */
    public String generator() {
        return generator;
    }

    /**
     * Never a start of its own: predicting a legacy generator would mean running it for chunks that do not exist yet, and legacy
     * generators keep state of their own (ChromatiCraft's dungeon generator records each chunk's outcome and skips it afterwards,
     * Witchery keeps a list of its structures and builds none near one, Thaumcraft keeps a map), so a dry run would change where
     * they really build. Starts are recorded as the generator builds.
     */
    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        // /place structure for a structure class (LegacyStructureClasses): built where the command stands. A generator's own id is
        // not placeable (running the whole generator again would also add its ores and plants to that chunk).
        net.minecraft.core.BlockPos at = LegacyPlace.at();
        if (at == null || !generator.startsWith(CLASS_PREFIX)) return Optional.empty();
        String type = generator.substring(CLASS_PREFIX.length());
        long seed = context.random().nextLong();
        return Optional.of(new GenerationStub(at, builder -> builder.addPiece(new LegacyPlacedPiece(type, at, seed))));
    }

    /** The prefix of {@link #generator()} for a structure class (its binary name follows). */
    public static final String CLASS_PREFIX = "class:";

    @Override
    public StructureType<?> type() {
        return TYPE;
    }
}
