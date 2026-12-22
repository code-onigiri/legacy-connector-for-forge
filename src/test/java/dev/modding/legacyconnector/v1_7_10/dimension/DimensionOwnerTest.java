package dev.modding.legacyconnector.v1_7_10.dimension;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

public class DimensionOwnerTest {
    private static final TreeMap<String, String> GREGTECH_JAR = new TreeMap<>(Map.of(
            "gregtech.GTMod", "gregtech", "kubatech.kubatech", "kubatech", "goodgenerator.main.GoodGenerator", "GoodGenerator",
            "toxiceverglades.GTPPEverglades", "ToxicEverglades"));

    @Test
    void theModWhosePackageHoldsTheProviderOwnsIt() {
        assertEquals("ToxicEverglades", DimensionIds.ownerInJar("toxiceverglades.world.WorldProviderMod", GREGTECH_JAR));
    }

    @Test
    void anUnclaimedProviderAlwaysGetsTheSameMod() {
        assertEquals("GoodGenerator", DimensionIds.ownerInJar("other.WorldProviderX", GREGTECH_JAR));
    }

    // every planet is in Galacticraft's jar, with the mods of its add-on planets
    @Test
    void aPlanetBelongsToTheModOfItsPackage() {
        var galacticraft = new TreeMap<>(Map.of("micdoodle8.mods.galacticraft.core.GalacticraftCore", "GalacticraftCore",
                "micdoodle8.mods.galacticraft.planets.GalacticraftPlanets", "GalacticraftMars"));
        assertEquals("GalacticraftCore", DimensionIds.ownerInJar("micdoodle8.mods.galacticraft.core.dimension.WorldProviderOrbit", galacticraft));
        assertEquals("GalacticraftMars", DimensionIds.ownerInJar("micdoodle8.mods.galacticraft.planets.mars.dimension.WorldProviderMars", galacticraft));
    }
}
