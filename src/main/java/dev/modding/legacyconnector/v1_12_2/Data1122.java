package dev.modding.legacyconnector.v1_12_2;

import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.server.packs.PackType;
import dev.modding.legacyconnector.core.pack.GeneratedPack;

/** Generated data for 1.12.2 content: enderman-carriable blocks, spawns (recipes and ore dictionary tags: the recipe pack, {@link dev.modding.legacyconnector.v1_12_2.bridge.RecipeBridge1122}). */
public final class Data1122 implements GeneratedPack.Contributor {
    @Override
    public void contribute(PackType type, Map<String, Supplier<byte[]>> out) {
        // the modern Patchouli reads book contents from the resource packs (clientside); only book.json stays in the mod jar's data folder
        if (type == PackType.CLIENT_RESOURCES) dev.modding.legacyconnector.compat.patchouli.PatchouliBooks1122.contribute(out);
        if (type != PackType.SERVER_DATA) return;
        dev.modding.legacyconnector.v1_12_2.bridge.RuntimeApis1122.generate(out);
        dev.modding.legacyconnector.v1_12_2.bridge.LegacyBiomes1122.contribute(out);
        dev.modding.legacyconnector.v1_12_2.bridge.LegacyWorldPresets1122.contribute(out);
        dev.modding.legacyconnector.v1_12_2.bridge.Spawns1122.contribute(out);
        dev.modding.legacyconnector.v1_12_2.bridge.BiomeBridge1122.contributeClimates(out);
        dev.modding.legacyconnector.v1_12_2.bridge.Records1122.contribute(out);
        dev.modding.legacyconnector.v1_12_2.bridge.ToolTags1122.contribute(out);
        dev.modding.legacyconnector.v1_12_2.bridge.FluidBridge1122.contributeTags(out);
        dev.modding.legacyconnector.v1_12_2.bridge.CommonTags1122.contribute(out);
        dev.modding.legacyconnector.compat.bettercombat.BetterCombatWeapons1122.contribute(out);
        dev.modding.legacyconnector.v1_12_2.dimension.Dimensions1122.contribute(out);
        if (dev.modding.legacyconnector.core.NativeMods.isLoaded("curios")) dev.modding.legacyconnector.compat.curios.CuriosBaubles1122.data(out);
        dev.modding.legacyconnector.compat.Compat1122.data(out);
    }
}
