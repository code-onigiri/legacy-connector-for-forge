package dev.modding.legacyconnector.v1_12_2.bridge;

import java.lang.reflect.Field;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/** Preserves modern loot metadata that has no corresponding 1.12 table fields. */
public final class LootMetadata1122 {
    private LootMetadata1122() {}

    @SuppressWarnings("unchecked")
    private static <T> T read(Class<?> owner, String name, Object value) {
        try {
            Field field = dev.modding.legacyconnector.core.util.SrgReflect.field(owner, name);
            field.setAccessible(true);
            return (T) field.get(value);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            throw new IllegalStateException("Cannot read modern loot metadata " + owner.getSimpleName() + "." + name, ex);
        }
    }

    public static List<LootItemCondition> conditions(LootPool pool) {
        return List.of(LootMetadata1122.<LootItemCondition[]>read(LootPool.class, "conditions", pool));
    }

    public static List<LootItemFunction> functions(LootPool pool) {
        return List.of(LootMetadata1122.<LootItemFunction[]>read(LootPool.class, "functions", pool));
    }

    public static List<LootPool> pools(LootTable table) {
        return List.copyOf(LootMetadata1122.<List<LootPool>>read(LootTable.class, "pools", table));
    }

    public static void removePool(LootTable table, LootPool pool) {
        List<LootPool> pools = read(LootTable.class, "pools", table);
        if (!pools.remove(pool)) throw new IllegalStateException("Native loot pool is no longer present");
    }

    /** Copies the source's modern-only table metadata onto replacement pools, without mutating either input. */
    public static LootTable withReplacementPools(LootTable source, LootTable replacement) {
        List<LootPool> pools = read(LootTable.class, "pools", replacement);
        LootItemFunction[] functions = read(LootTable.class, "functions", source);
        ResourceLocation sequence = read(LootTable.class, "randomSequence", source);
        var builder = LootTable.lootTable().setParamSet(source.getParamSet());
        if (sequence != null) builder.setRandomSequence(sequence);
        for (var function : functions) builder.apply(() -> function);
        LootTable result = builder.build();
        for (var pool : pools) result.addPool(pool);
        return result;
    }
}
