package dev.modding.legacyconnector.compat.rple;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import legacyconnector.v1_7_10.com.falsepattern.rple.api.common.ServerColorHelper;
import legacyconnector.v1_7_10.com.falsepattern.rple.api.common.block.RPLEBlock;
import legacyconnector.v1_7_10.com.falsepattern.rple.api.common.block.RPLECustomBlockBrightness;
import legacyconnector.v1_7_10.com.falsepattern.rple.api.common.block.RPLECustomBlockTranslucency;
import legacyconnector.v1_7_10.com.falsepattern.rple.api.common.color.DefaultColor;
import legacyconnector.v1_7_10.com.falsepattern.rple.api.common.color.RPLENamedColor;
import legacyconnector.v1_7_10.com.falsepattern.rple.api.common.colorizer.RPLEBlockColorRegistry;
import legacyconnector.v1_7_10.com.falsepattern.rple.api.common.colorizer.RPLEBlockColorizer;
import legacyconnector.v1_7_10.com.falsepattern.rple.api.common.entity.EntityColorizerFunction;
import legacyconnector.v1_7_10.com.falsepattern.rple.api.common.entity.RPLECustomEntityBrightness;
import legacyconnector.v1_7_10.com.falsepattern.rple.api.common.event.BlockColorRegistrationEvent;
import legacyconnector.v1_7_10.com.falsepattern.rple.api.common.event.EntityColorRegistrationEvent;
import legacyconnector.v1_7_10.com.falsepattern.rple.api.common.event.ItemColorRegistrationEvent;
import legacyconnector.v1_7_10.com.falsepattern.rple.api.common.item.ItemColorizerFunction;
import legacyconnector.v1_7_10.com.falsepattern.rple.api.common.item.RPLECustomItemBrightness;
import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.world.IBlockAccess;
import net.minecraft.world.level.block.state.pattern.BlockInWorld;
import dev.modding.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter;
import dev.modding.legacyconnector.v1_7_10.bridge.BlockAccessView;
import dev.modding.legacyconnector.v1_7_10.bridge.BlockBridge;
import dev.modding.legacyconnector.v1_7_10.bridge.EntityBridge;
import dev.modding.legacyconnector.v1_7_10.bridge.ItemBridge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Hosts RPLE's API for legacy mods (the shim under {@code com/falsepattern/rple/api}): their registration events run, so colors registered
 * in loops or worked out while loading count, and blocks, entities and items that work out their color while the game runs are asked by the
 * modern Colorful Lighting through its provider API ({@code LightColorProviders}, found by reflection: an upstream Colorful Lighting without
 * it keeps the colors of the light files only).
 */
public final class HostedRple {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Light");
    private static final String PROVIDERS = "me.erykczy.colorfullighting.api.LightColorProviders";
    private static final int NONE = BlockColors.NONE;

    private record Ranked<T>(T function, int index) {}

    private static boolean posted;
    private static final BlockColors.Table REGISTERED = new BlockColors.Table();
    private static final List<Ranked<EntityColorizerFunction>> ENTITY_FUNCTIONS = new ArrayList<>();
    private static final List<Ranked<ItemColorizerFunction>> ITEM_FUNCTIONS = new ArrayList<>();
    private static volatile List<EntityColorizerFunction> entityFunctions = List.of();
    private static volatile List<ItemColorizerFunction> itemFunctions = List.of();
    /** The color files' tables of the last resource reload, for {@code rple$getConfigured...}: the user's first. */
    private static volatile BlockColors.Table configuredUser = new BlockColors.Table();
    private static volatile BlockColors.Table configuredOther = new BlockColors.Table();

    private HostedRple() {}

    // ------------------------------------------------------------------ registration events

    /**
     * Posts the registration events once, on FML's common bus as RPLE did (after every mod loaded), and returns what the block event
     * registered.
     *
     * @param palette the named colors of the user's RPLE jar (constant name to {@code 0xRGB}), empty without it
     */
    static synchronized BlockColors.Table postRegistrations(Map<String, Integer> palette) {
        if (posted) return REGISTERED;
        posted = true;
        DefaultColor.mcc$adopt(palette);
        var bus = legacyconnector.v1_7_10.cpw.mods.fml.common.FMLCommonHandler.instance().bus();
        try {
            bus.post(new BlockColorRegistrationEvent(new Registry()));
            bus.post(new ItemColorRegistrationEvent((callback, index) -> {
                synchronized (HostedRple.class) {
                    ITEM_FUNCTIONS.add(new Ranked<>(callback, index));
                }
            }));
            bus.post(new EntityColorRegistrationEvent((callback, index) -> {
                synchronized (HostedRple.class) {
                    ENTITY_FUNCTIONS.add(new Ranked<>(callback, index));
                }
            }));
        } catch (RuntimeException | LinkageError ex) {
            LOG.warn("The colored light registrations of legacy mods failed partway", ex);
        }
        ITEM_FUNCTIONS.sort(Comparator.comparingInt(Ranked::index));
        ENTITY_FUNCTIONS.sort(Comparator.comparingInt(Ranked::index));
        itemFunctions = ITEM_FUNCTIONS.stream().map(Ranked::function).toList();
        entityFunctions = ENTITY_FUNCTIONS.stream().map(Ranked::function).toList();
        if (!REGISTERED.brightness.isEmpty() || !REGISTERED.translucency.isEmpty() || !ITEM_FUNCTIONS.isEmpty() || !ENTITY_FUNCTIONS.isEmpty()) {
            LOG.info("Legacy light colors registered while loading: {} light source(s), {} filter(s), {} item and {} entity color function(s)",
                    REGISTERED.brightness.size(), REGISTERED.translucency.size(), ITEM_FUNCTIONS.size(), ENTITY_FUNCTIONS.size());
        }
        return REGISTERED;
    }

    static void setConfigured(BlockColors.Table user, BlockColors.Table other) {
        configuredUser = user;
        configuredOther = other;
    }

    /** Collects {@code colorizeBlock(...).brightness(...).apply()} into {@link #REGISTERED}. */
    private static final class Registry implements RPLEBlockColorRegistry {
        @Override
        public RPLEBlockColorizer colorizeBlock(Block block) {
            return new Colorizer(block == null ? null : idOf(block, -1));
        }

        @Override
        public RPLEBlockColorizer colorizeBlock(Block block, int blockMeta) {
            return new Colorizer(block == null || blockMeta < 0 ? null : idOf(block, blockMeta));
        }

        @Override
        public RPLEBlockColorizer colorizeBlock(String blockID) {
            return new Colorizer(BlockColors.BlockId.parse(blockID));
        }

        private static BlockColors.BlockId idOf(Block block, int meta) {
            String name = BlockBridge.nameOf(block);
            return name == null ? null : new BlockColors.BlockId(name, meta);
        }
    }

    private static final class Colorizer implements RPLEBlockColorizer {
        private final BlockColors.BlockId id;
        private int brightness = NONE;
        private int translucency = NONE;

        Colorizer(BlockColors.BlockId id) {
            this.id = id;
        }

        @Override
        public RPLEBlockColorizer brightness(short color) {
            brightness = color < 0 ? NONE : color & 0xFFF;
            return this;
        }

        @Override
        public RPLEBlockColorizer brightness(RPLENamedColor color) {
            return color == null ? this : brightness(color.rgb16());
        }

        @Override
        public RPLEBlockColorizer translucency(short color) {
            translucency = color < 0 ? NONE : color & 0xFFF;
            return this;
        }

        @Override
        public RPLEBlockColorizer translucency(RPLENamedColor color) {
            return color == null ? this : translucency(color.rgb16());
        }

        @Override
        public void apply() {
            synchronized (HostedRple.class) {
                if (id == null) {
                    REGISTERED.unreadable++;
                    return;
                }
                // a later registration of the same block wins, as in RPLE
                if (brightness != NONE) BlockColors.Table.set(REGISTERED.brightness, id, brightness);
                if (translucency != NONE) BlockColors.Table.set(REGISTERED.translucency, id, translucency);
            }
        }
    }

    // ------------------------------------------------------------------ RPLEBlock

    public static RPLEBlock block(Block block) {
        return new BlockView(block);
    }

    /** A block's colors as RPLE reported them: configured (files and registrations), else the block's own, else from its vanilla light. */
    private record BlockView(Block block) implements RPLEBlock {
        private short configured(boolean brightness, int meta) {
            String name = BlockBridge.nameOf(block);
            if (name == null) return -1;
            for (BlockColors.Table t : new BlockColors.Table[] {configuredUser, configuredOther}) {
                BlockColors c = (brightness ? t.brightness : t.translucency).get(name);
                if (c == null) continue;
                int v = meta < 0 ? c.base() : c.at(meta & 15);
                if (v != NONE) return (short) v;
            }
            return -1;
        }

        private static short grey(int level) {
            level = Math.max(0, Math.min(15, level));
            return (short) (level * 0x111);
        }

        private static short see(int opacity) {
            return grey(15 - Math.max(0, Math.min(15, opacity)));
        }

        // fallback: the vanilla light level and opacity as uncolored light
        @Override public short rple$getFallbackBrightnessColor() { return grey(block.getLightValue()); }
        @Override public short rple$getFallbackBrightnessColor(int meta) { return grey(block.getLightValue()); }
        @Override public short rple$getFallbackBrightnessColor(IBlockAccess w, int meta, int x, int y, int z) { return grey(block.getLightValue(w, x, y, z)); }
        @Override public short rple$getFallbackTranslucencyColor() { return see(block.getLightOpacity()); }
        @Override public short rple$getFallbackTranslucencyColor(int meta) { return see(block.getLightOpacity()); }
        @Override public short rple$getFallbackTranslucencyColor(IBlockAccess w, int meta, int x, int y, int z) { return see(block.getLightOpacity(w, x, y, z)); }

        // raw: the block's own answer, else the fallback
        @Override public short rple$getRawBrightnessColor() {
            return block instanceof RPLECustomBlockBrightness c && c.rple$getCustomBrightnessColor() >= 0 ? c.rple$getCustomBrightnessColor() : rple$getFallbackBrightnessColor();
        }
        @Override public short rple$getRawBrightnessColor(int meta) {
            return block instanceof RPLECustomBlockBrightness c && c.rple$getCustomBrightnessColor(meta) >= 0 ? c.rple$getCustomBrightnessColor(meta) : rple$getFallbackBrightnessColor(meta);
        }
        @Override public short rple$getRawBrightnessColor(IBlockAccess w, int meta, int x, int y, int z) {
            if (block instanceof RPLECustomBlockBrightness c) {
                short v = c.rple$getCustomBrightnessColor(w, meta, x, y, z);
                if (v >= 0) return v;
            }
            return rple$getFallbackBrightnessColor(w, meta, x, y, z);
        }
        private short rawTranslucency() {
            return block instanceof RPLECustomBlockTranslucency c && c.rple$getCustomTranslucencyColor() >= 0 ? c.rple$getCustomTranslucencyColor() : rple$getFallbackTranslucencyColor();
        }
        private short rawTranslucency(int meta) {
            return block instanceof RPLECustomBlockTranslucency c && c.rple$getCustomTranslucencyColor(meta) >= 0 ? c.rple$getCustomTranslucencyColor(meta) : rple$getFallbackTranslucencyColor(meta);
        }
        private short rawTranslucency(IBlockAccess w, int meta, int x, int y, int z) {
            if (block instanceof RPLECustomBlockTranslucency c) {
                short v = c.rple$getCustomTranslucencyColor(w, meta, x, y, z);
                if (v >= 0) return v;
            }
            return rple$getFallbackTranslucencyColor(w, meta, x, y, z);
        }
        @Override public short rple$getRawOpacityColor() { return ServerColorHelper.RGB16OpacityTranslucentSwap(rawTranslucency()); }
        @Override public short rple$getRawOpacityColor(int meta) { return ServerColorHelper.RGB16OpacityTranslucentSwap(rawTranslucency(meta)); }
        @Override public short rple$getRawOpacityColor(IBlockAccess w, int meta, int x, int y, int z) {
            return ServerColorHelper.RGB16OpacityTranslucentSwap(rawTranslucency(w, meta, x, y, z));
        }

        // configured
        @Override public short rple$getConfiguredBrightnessColor() { return configured(true, -1); }
        @Override public short rple$getConfiguredBrightnessColor(int meta) { return configured(true, meta); }
        @Override public short rple$getConfiguredTranslucencyColor() { return configured(false, -1); }
        @Override public short rple$getConfiguredTranslucencyColor(int meta) { return configured(false, meta); }

        // the color in use: configured first
        @Override public short rple$getBrightnessColor() { short v = configured(true, -1); return v >= 0 ? v : rple$getRawBrightnessColor(); }
        @Override public short rple$getBrightnessColor(int meta) { short v = configured(true, meta); return v >= 0 ? v : rple$getRawBrightnessColor(meta); }
        @Override public short rple$getBrightnessColor(IBlockAccess w, int meta, int x, int y, int z) {
            short v = configured(true, meta);
            return v >= 0 ? v : rple$getRawBrightnessColor(w, meta, x, y, z);
        }
        @Override public short rple$getTranslucencyColor() { short v = configured(false, -1); return v >= 0 ? v : rawTranslucency(); }
        @Override public short rple$getTranslucencyColor(int meta) { short v = configured(false, meta); return v >= 0 ? v : rawTranslucency(meta); }
        @Override public short rple$getTranslucencyColor(IBlockAccess w, int meta, int x, int y, int z) {
            short v = configured(false, meta);
            return v >= 0 ? v : rawTranslucency(w, meta, x, y, z);
        }
    }

    // ------------------------------------------------------------------ colors worked out while the game runs

    /** Hands Colorful Lighting the functions that ask legacy blocks, entities and items for their color. Client only, once. */
    static void registerProviders() {
        Class<?> api;
        try {
            api = Class.forName(PROVIDERS, true, HostedRple.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError ex) {
            LOG.info("This Colorful Lighting has no light color provider API: colors legacy mods work out while the game runs are not used");
            return;
        }
        try {
            Predicate<net.minecraft.world.level.block.Block> blocks = b -> b instanceof LegacyBlockAdapter a
                    && (a.legacy() instanceof RPLECustomBlockBrightness || a.legacy() instanceof RPLECustomBlockTranslucency);
            ToIntFunction<BlockInWorld> emission = at -> at.getState() != null && BlockBridge.legacyBlock(at.getState()) instanceof RPLECustomBlockBrightness c
                    ? color(c.rple$getCustomBrightnessColor(world(at), BlockBridge.legacyMeta(at.getState()), at.getPos().getX(), at.getPos().getY(), at.getPos().getZ()))
                    : NONE;
            ToIntFunction<BlockInWorld> filter = at -> at.getState() != null && BlockBridge.legacyBlock(at.getState()) instanceof RPLECustomBlockTranslucency c
                    ? color(c.rple$getCustomTranslucencyColor(world(at), BlockBridge.legacyMeta(at.getState()), at.getPos().getX(), at.getPos().getY(), at.getPos().getZ()))
                    : NONE;
            api.getMethod("registerBlocks", Predicate.class, ToIntFunction.class, ToIntFunction.class).invoke(null, blocks, emission, filter);
            api.getMethod("registerEntities", ToIntFunction.class).invoke(null, (ToIntFunction<net.minecraft.world.entity.Entity>) HostedRple::entityColor);
            api.getMethod("registerItems", ToIntFunction.class).invoke(null, (ToIntFunction<net.minecraft.world.item.ItemStack>) HostedRple::itemColor);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            LOG.warn("The light colors legacy mods work out while the game runs cannot be handed to Colorful Lighting", ex);
        }
    }

    private static IBlockAccess world(BlockInWorld at) {
        return BlockAccessView.of(at.getLevel());
    }

    private static int color(short rgb16) {
        return rgb16 < 0 ? NONE : rgb16 & 0xFFF;
    }

    private static int entityColor(net.minecraft.world.entity.Entity entity) {
        if (EntityBridge.knownView(entity) instanceof RPLECustomEntityBrightness c) {
            int v = color(c.rple$getCustomBrightnessColor());
            if (v != NONE) return v;
        }
        List<EntityColorizerFunction> functions = entityFunctions;
        if (functions.isEmpty()) return NONE;
        var view = EntityBridge.wrap(entity);
        for (EntityColorizerFunction f : functions) {
            int v = color(f.get(view));
            if (v != NONE) return v;
        }
        return NONE;
    }

    private static int itemColor(net.minecraft.world.item.ItemStack stack) {
        List<ItemColorizerFunction> functions = itemFunctions;
        if (functions.isEmpty() && !(ItemBridge.legacyItemOf(stack) instanceof RPLECustomItemBrightness)) return NONE;
        var view = legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$wrap(stack);
        if (view == null) return NONE;
        if (view.getItem() instanceof RPLECustomItemBrightness c) {
            int v = color(c.rple$getCustomBrightnessColor(view));
            if (v != NONE) return v;
        }
        for (ItemColorizerFunction f : functions) {
            int v = color(f.get(view));
            if (v != NONE) return v;
        }
        return NONE;
    }
}
