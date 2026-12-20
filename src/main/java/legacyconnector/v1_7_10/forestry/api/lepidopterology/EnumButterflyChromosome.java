// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.lepidopterology;

import java.util.Locale;
import legacyconnector.v1_7_10.forestry.api.genetics.*;

public enum EnumButterflyChromosome implements IChromosomeType {
    SPECIES(IAlleleButterflySpecies.class), SIZE(IAlleleFloat.class), SPEED(IAlleleFloat.class), LIFESPAN(IAlleleInteger.class),
    METABOLISM(IAlleleInteger.class), FERTILITY(IAlleleInteger.class), TEMPERATURE_TOLERANCE(IAlleleTolerance.class),
    HUMIDITY_TOLERANCE(IAlleleTolerance.class), NOCTURNAL(IAlleleBoolean.class), TOLERANT_FLYER(IAlleleBoolean.class),
    FIRE_RESIST(IAlleleBoolean.class), FLOWER_PROVIDER(IAlleleFlowers.class), EFFECT(IAlleleButterflyEffect.class), TERRITORY(IAlleleArea.class);

    public static final EnumButterflyChromosome[] VALUES = values();
    final Class<? extends IAllele> clss;

    EnumButterflyChromosome(Class<? extends IAllele> clss) {
        this.clss = clss;
    }

    public Class<? extends IAllele> getAlleleClass() {
        return clss;
    }

    public String getName() {
        return toString().toLowerCase(Locale.ENGLISH);
    }

    public ISpeciesRoot getSpeciesRoot() {
        return ButterflyManager.butterflyRoot;
    }
}
