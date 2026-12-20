// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.apiculture;

import java.util.Locale;
import legacyconnector.v1_7_10.forestry.api.genetics.*;

public enum EnumBeeChromosome implements IChromosomeType {
    SPECIES(IAlleleBeeSpecies.class), SPEED(IAlleleFloat.class), LIFESPAN(IAlleleInteger.class), FERTILITY(IAlleleInteger.class),
    TEMPERATURE_TOLERANCE(IAlleleTolerance.class), NOCTURNAL(IAlleleBoolean.class), HUMIDITY(IAllele.class), HUMIDITY_TOLERANCE(IAlleleTolerance.class),
    TOLERANT_FLYER(IAlleleBoolean.class), CAVE_DWELLING(IAlleleBoolean.class), FLOWER_PROVIDER(IAlleleFlowers.class), FLOWERING(IAlleleInteger.class),
    TERRITORY(IAlleleArea.class), EFFECT(IAlleleBeeEffect.class);

    public static final EnumBeeChromosome[] VALUES = values();
    final Class<? extends IAllele> clss;

    EnumBeeChromosome(Class<? extends IAllele> clss) {
        this.clss = clss;
    }

    public Class<? extends IAllele> getAlleleClass() {
        return clss;
    }

    public String getName() {
        return toString().toLowerCase(Locale.ENGLISH);
    }

    public ISpeciesRoot getSpeciesRoot() {
        return BeeManager.beeRoot;
    }
}
