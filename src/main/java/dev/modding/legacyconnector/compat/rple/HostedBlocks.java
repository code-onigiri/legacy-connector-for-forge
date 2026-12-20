package dev.modding.legacyconnector.compat.rple;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import legacyconnector.v1_7_10.net.minecraft.block.Block;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import dev.modding.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter;
import dev.modding.legacyconnector.v1_7_10.bridge.BlockBridge;

/** Legacy block ids of the running game as modern block states (renamed ids, subtype blocks and vanilla's flattening included). */
final class HostedBlocks implements LightRules.Lookup {
    HostedBlocks() {
        // vanilla's blocks get their legacy names when this class loads, which without a 1.7.10 mod nothing else causes
        java.util.Objects.requireNonNull(legacyconnector.v1_7_10.net.minecraft.init.Blocks.stone);
    }

    @Override
    public List<List<LightRules.Target>> apply(String id) {
        Block block = BlockBridge.byName(id);
        if (block == null) return null;
        // a modern-only block of that id (the mod's own 1.21 version) has no metadata to tell colors apart by
        boolean metas = block.mcc$modern instanceof LegacyBlockAdapter || block.mcc$vanilla != null && block.mcc$vanilla.legacyId() >= 0;
        List<List<LightRules.Target>> out = new ArrayList<>();
        boolean any = false;
        for (int meta = 0; meta < (metas ? 16 : 1); meta++) {
            List<LightRules.Target> targets = new ArrayList<>(2);
            BlockState state = BlockBridge.toModern(block, meta);
            add(targets, state);
            if (state.getBlock() instanceof LegacyBlockAdapter a) {
                LegacyBlockAdapter deep = a.familyBase().deepVariant(); // an ore's deepslate twin glows like it
                if (deep != null) add(targets, deep.stateForMeta(meta));
            }
            any |= !targets.isEmpty();
            out.add(targets);
        }
        return any ? out : null;
    }

    private static void add(List<LightRules.Target> out, BlockState state) {
        if (!state.isAir() && !state.is(Blocks.BARRIER)) out.add(target(state)); // else nothing of 1.21 stands for that metadata
    }

    static LightRules.Target target(BlockState state) {
        boolean own = state.getBlock() instanceof LegacyBlockAdapter;
        Map<String, String> props = new HashMap<>();
        Map<String, String> defaults = new HashMap<>();
        Set<String> lightProps = new HashSet<>();
        for (Property<?> p : state.getProperties()) {
            props.put(p.getName(), value(state, p));
            defaults.put(p.getName(), value(state.getBlock().defaultBlockState(), p));
            if (!own && changesLight(state, p)) lightProps.add(p.getName());
        }
        return new LightRules.Target(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(), own, props, defaults, lightProps);
    }

    private static <T extends Comparable<T>> String value(BlockState state, Property<T> p) {
        return p.getName(state.getValue(p));
    }

    private static <T extends Comparable<T>> boolean changesLight(BlockState state, Property<T> p) {
        int light = state.getLightEmission();
        for (T v : p.getPossibleValues()) if (state.setValue(p, v).getLightEmission() != light) return true;
        return false;
    }

    /** The legacy id of the block a mod's static field holds, or null (class absent, field empty). */
    static String idOfField(String owner, String field) {
        try {
            var f = Class.forName(owner.replace('/', '.'), false, HostedBlocks.class.getClassLoader()).getDeclaredField(field);
            f.setAccessible(true);
            return f.get(null) instanceof Block block ? BlockBridge.nameOf(block) : null;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            return null;
        }
    }
}
