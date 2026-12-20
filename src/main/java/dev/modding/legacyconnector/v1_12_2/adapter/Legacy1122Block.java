package dev.modding.legacyconnector.v1_12_2.adapter;

import legacyconnector.v1_12_2.net.minecraft.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * A real 1.21.1 block standing in for a 1.12.2 mod block: {@link Legacy1122PlainBlock} (and its entity, fluid and deepslate-ore kinds) or,
 * for a mod's track (a legacy {@code BlockRailBase}), {@link Legacy1122RailBlock}, a modern rail. Both forward to the same logic,
 * {@link Legacy1122BlockCore}. A 1.12 block saved its state as 4 metadata bits, kept as the one {@link #META} property and mapped to the legacy
 * state through the block's own {@code getStateFromMeta}/{@code getMetaFromState}; build a state of a metadata value with
 * {@link #stateForMeta} (a rail's shape follows the metadata).
 *
 * <p>Gameplay hooks the mod's block overrides are forwarded with legacy worlds, positions, states and players (as the 1.7.10 adapter
 * does); hooks it does not override keep the modern behaviour. Translated semantics:</p>
 * <ul>
 *     <li>right click: 1.12 called {@code onBlockActivated} for each hand before the item was used; the modern {@code useItemOn} runs
 *     for each hand (also an empty one), so it is the one forwarded, and a false answer lets the item be used;</li>
 *     <li>drops: computed by the legacy code ({@code getItemDropped}, {@code quantityDropped}, {@code damageDropped}, silk touch),
 *     not by loot tables; a mod's own {@code harvestBlock} replaces the modern harvesting;</li>
 *     <li>random ticks: the legacy {@code randomTick} (an update tick by default) when the block asked for them.</li>
 * </ul>
 */
public interface Legacy1122Block extends Legacy1122BlockHostBase, net.minecraft.world.level.block.BonemealableBlock {
    IntegerProperty META = Legacy1122BlockCore.META;

    /**
     * Whether the block's or item's class declares the method below the base class: the mod's own classes and the shim's vanilla
     * subclasses (BlockFalling, BlockRotatedPillar, ...) count; Block, Item and ItemBlock themselves do not (their defaults are what
     * the modern game already does); synthesized vanilla classes only pass calls up, so they are looked through.
     */
    static boolean overrides(Object obj, String name, Class<?>... params) {
        return Legacy1122BlockCore.overrides(obj, name, params);
    }

    /** Whether the block's class answers {@code collisionRayTrace} itself (the hit then carries what the mod's ray tracer found: sub-hit indices, cuboids). */
    static boolean mcc$tracesOwnRays(Block block) {
        return Legacy1122BlockCore.mcc$tracesOwnRays(block);
    }

    /** This host as the modern block it is. */
    default net.minecraft.world.level.block.Block block() {
        return (net.minecraft.world.level.block.Block) this;
    }

    // Block's own methods, declared so that code holding the shared type reaches them (every host is a Block)

    BlockState defaultBlockState();

    net.minecraft.world.item.Item asItem();

    net.minecraft.world.level.block.state.StateDefinition<net.minecraft.world.level.block.Block, BlockState> getStateDefinition();

    String getDescriptionId();
}
