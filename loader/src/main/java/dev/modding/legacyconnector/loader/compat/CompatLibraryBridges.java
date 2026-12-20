package dev.modding.legacyconnector.loader.compat;

import java.util.List;
import dev.modding.legacyconnector.loader.LibraryBridges.Bridge;

/**
 * Library bridges for one specific mod. They live here, not in the core bridge table, so the core stays free of mod names
 * (tools/dev/check_mod_specific.py); {@code LibraryBridges.KNOWN} includes this list. Each entry is labelled and easy to remove.
 */
public final class CompatLibraryBridges {
    private CompatLibraryBridges() {}

    public static final List<Bridge> BRIDGES = java.util.stream.Stream.concat(java.util.stream.Stream.concat(java.util.stream.Stream.of(
            // Avaritiaddons (1.12.2) extreme crafting is mapped to the native Re:Avaritia recipes and content.
            new Bridge("avaritia", "morph/avaritia/", "avaritia", "avaritia1122"),
            // Better Questing (1.7.10 and 1.12.2): with FTB Quests installed the legacy jar (and its bq_standard expansion) is not loaded and its
            // book is converted to FTB Quests at server start (runtime compat/betterquesting). The API root names no real package: the layer
            // provides no Better Questing API, so add-ons that call it are not supported with the bridge on.
            new Bridge("betterquesting", "betterquesting/__bridged__/", "ftbquests", "betterquesting"),
            // Hardcore Questing Mode (1.7.10, mod id HardcoreQuesting): same scheme, its config/hqm book is converted at server start
            // (runtime compat/hqm). Toggle bridges.hqm.enabled.
            new Bridge("HardcoreQuesting", "hardcorequesting/__bridged__/", "ftbquests", "hqm"),
            // Forestry 4.x's API (1.7.10 bee, machine and backpack addons: Gendustry, Magic Bees, ...) runs on Forestry Community Edition:
            // legacy species, effects, flowers and mutations become modern Forestry content, machine recipes modern recipes (runtime
            // compat/forestry). Forestry CE's own API is also forestry.api, so the legacy one is relocated; a legacy Forestry jar is not loaded.
            new Bridge("Forestry", "forestry/api/", "forestry", "forestry"),
            // Fluidlogged API (1.12.2, mod id fluidlogged_api): fluids inside blocks are 1.21.1's own waterlogging. The jar (and its 109 coremod
            // hooks into the removed 1.12 fluid code) is not loaded; its public API runs on the modern fluid state (shim
            // legacyconnector/v1_12_2/git/jbredwards/fluidlogged_api/api, runtime v1_12_2/compat/fluidlogged). Toggle bridges.fluidlogged.enabled.
            new Bridge("fluidlogged_api", "git/jbredwards/fluidlogged_api/api/", null, "fluidlogged"),
            // RPLE (1.7.10 colored lighting) is an engine mod and never loads; with the modern Colorful Lighting installed its API is hosted
            // (shim legacyconnector/v1_7_10/com/falsepattern/rple/api, runtime compat/rple/HostedRple): mods' registration events run and the
            // colors their blocks, entities and items work out while the game runs reach Colorful Lighting. Toggle bridges.rple.enabled.
            new Bridge("rple", "com/falsepattern/rple/api/", "colorful_lighting", "rple")),
            // Forestry 4 internals that add-ons extend or call (Magic Bees' magic apiary and effect ring): exact classes, re-implemented in
            // the shim (legacyconnector/v1_7_10/forestry); the rest of Forestry's internals is not bridged.
            java.util.stream.Stream.of("apiculture/IApiary", "apiculture/inventory/IApiaryInventory", "apiculture/ApiaryBeeListener",
                    "apiculture/genetics/BeeGenome", "core/inventory/ItemInventory", "core/gui/ContainerItemInventory", "core/gui/GuiForestry")
                    .map(c -> new Bridge("Forestry", "forestry/" + c, "forestry", "forestry"))),
            // MineTweaker 3 (1.7.10, mod id MineTweaker3): the add-on API (actions, ingredients, stacks, commands) runs on native
            // CraftTweaker; the MineTweaker3 jar itself is not loaded while CraftTweaker is installed. Exact classes only: every
            // class listed here exists in the 1.7.10 shim (legacyconnector/v1_7_10/minetweaker), the rest of the API is not bridged.
            java.util.stream.Stream.of(
                    "IUndoableAction", "IBracketHandler", "IRecipeRemover", "MineTweakerAPI", "MineTweakerImplementationAPI",
                    "api/item/IIngredient", "api/item/IItemStack", "api/item/IItemTransformer", "api/item/IItemCondition",
                    "api/item/IItemDefinition", "api/item/IngredientAny", "api/item/IngredientOr", "api/item/IngredientStack",
                    "api/item/WeightedItemStack", "api/liquid/ILiquidStack", "api/liquid/ILiquidDefinition",
                    "api/oredict/IOreDict", "api/oredict/IOreDictEntry", "api/player/IPlayer", "api/chat/IChatMessage",
                    "api/server/ICommandFunction", "api/server/ICommandValidator", "api/server/ICommandTabCompletion",
                    "api/server/IServer", "api/minecraft/MineTweakerMC", "util/IEventHandler", "api/event/IEventHandle", "mc1710/item/MCItemStack", "mc1710/liquid/MCLiquidStack")
                    .map(c -> new Bridge("MineTweaker3", "minetweaker/" + c, "crafttweaker", "minetweaker1710"))).toList();
}
