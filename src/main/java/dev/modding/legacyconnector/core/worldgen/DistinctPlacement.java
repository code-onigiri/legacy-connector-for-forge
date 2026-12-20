package dev.modding.legacyconnector.core.worldgen;

import com.mojang.serialization.Codec;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;

/**
 * {@code legacyconnector:distinct}: a placement step that passes every position on unchanged and only carries the id of the placed feature it is
 * written into, so two placed features with otherwise the same data load as unequal objects.
 *
 * <p>Vanilla's per-step feature list ({@code FeatureSorter}) puts features in order by equality and finds them by identity when a chunk is
 * decorated: of two equal placed features only the first is listed, and decorating with the other fails (index -1); naming both by one id
 * instead joins the orders of every biome using them, which is a feature order cycle when two biomes list them differently. Mods that built a
 * feature object per biome (1.16 Biomes O' Plenty) get an id per object from the layer, many of them written the same; the data writer adds this
 * step to every copy after the first ({@code WorldgenData1192}).
 */
public final class DistinctPlacement extends PlacementModifier {
    public static final Codec<DistinctPlacement> CODEC = Codec.STRING.fieldOf("of").xmap(DistinctPlacement::new, p -> p.of).codec();
    public static volatile PlacementModifierType<DistinctPlacement> type;

    private final String of;

    public DistinctPlacement(String of) {
        this.of = of;
    }

    @Override
    public Stream<BlockPos> getPositions(PlacementContext context, RandomSource random, BlockPos pos) {
        return Stream.of(pos);
    }

    @Override
    public PlacementModifierType<?> type() {
        return type;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof DistinctPlacement d && d.of.equals(of);
    }

    @Override
    public int hashCode() {
        return of.hashCode();
    }

    @Override
    public String toString() {
        return "distinct(" + of + ")";
    }
}
