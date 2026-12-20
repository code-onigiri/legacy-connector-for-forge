// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.arboriculture;

import java.util.Locale;
import legacyconnector.v1_7_10.forestry.api.genetics.*;

public enum EnumTreeChromosome implements IChromosomeType {
    SPECIES(IAlleleTreeSpecies.class), GROWTH(IAlleleGrowth.class), HEIGHT(IAlleleFloat.class), FERTILITY(IAlleleFloat.class),
    FRUITS(IAlleleFruit.class), YIELD(IAlleleFloat.class), PLANT(IAllelePlantType.class), SAPPINESS(IAlleleFloat.class),
    TERRITORY(IAlleleArea.class), EFFECT(IAlleleLeafEffect.class), MATURATION(IAlleleInteger.class), GIRTH(IAlleleInteger.class),
    FIREPROOF(IAlleleBoolean.class);

    public static final EnumTreeChromosome[] VALUES = values();
    final Class<? extends IAllele> clss;

    EnumTreeChromosome(Class<? extends IAllele> clss) {
        this.clss = clss;
    }

    public Class<? extends IAllele> getAlleleClass() {
        return clss;
    }

    public String getName() {
        return toString().toLowerCase(Locale.ENGLISH);
    }

    public ISpeciesRoot getSpeciesRoot() {
        return TreeManager.treeRoot;
    }
}
