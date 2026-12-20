package dev.modding.legacyconnector.core.scripts;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * {@code legacyconnector:script_loot}: what a legacy script changed in loot, as a global loot modifier on the tables it names. MineTweaker's
 * {@code vanilla.seeds.removeSeed/addSeed} (the grass tables), {@code vanilla.loot.removeChestLoot/addChestLoot} (the chest a legacy
 * category became) and CraftTweaker's entity drops ({@code <entity:x>.clearDrops/removeDrop/addDrop}, the entity's table). {@code clear}
 * empties the loot, {@code remove} takes those items out, {@code add} rolls each drop ({@code chance} 0..1, then {@code min}..{@code max}).
 */
public final class ScriptLootModifier extends LootModifier {
    /** One added drop. */
    public record Drop(ResourceLocation item, int min, int max, float chance) {
        public static final Codec<Drop> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("item").forGetter(Drop::item),
                Codec.INT.optionalFieldOf("min", 1).forGetter(Drop::min),
                Codec.INT.optionalFieldOf("max", 1).forGetter(Drop::max),
                Codec.FLOAT.optionalFieldOf("chance", 1f).forGetter(Drop::chance)).apply(i, Drop::new));
    }

    public static final Codec<ScriptLootModifier> CODEC = RecordCodecBuilder.create(inst -> codecStart(inst)
            .and(ResourceLocation.CODEC.listOf().fieldOf("tables").forGetter(m -> m.tables))
            .and(Codec.BOOL.optionalFieldOf("clear", false).forGetter(m -> m.clear))
            .and(ResourceLocation.CODEC.listOf().optionalFieldOf("remove", List.of()).forGetter(m -> m.remove))
            .and(Drop.CODEC.listOf().optionalFieldOf("add", List.of()).forGetter(m -> m.add))
            .apply(inst, ScriptLootModifier::new));
    public static final DeferredRegister<Codec<? extends IGlobalLootModifier>> REGISTER =
            DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, "legacyconnector");
    public static final RegistryObject<Codec<ScriptLootModifier>> SERIALIZER =
            REGISTER.register("script_loot", () -> CODEC);

    private final List<ResourceLocation> tables;
    private final boolean clear;
    private final List<ResourceLocation> remove;
    private final List<Drop> add;

    public ScriptLootModifier(LootItemCondition[] conditions, List<ResourceLocation> tables, boolean clear, List<ResourceLocation> remove,
                              List<Drop> add) {
        super(conditions);
        this.tables = List.copyOf(tables);
        this.clear = clear;
        this.remove = List.copyOf(remove);
        this.add = List.copyOf(add);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        if (!tables.contains(context.getQueriedLootTableId())) return loot;
        if (clear) loot.clear();
        else if (!remove.isEmpty()) loot.removeIf(s -> remove.contains(BuiltInRegistries.ITEM.getKey(s.getItem())));
        for (Drop d : add) {
            if (context.getRandom().nextFloat() >= d.chance()) continue;
            Item item = BuiltInRegistries.ITEM.get(d.item());
            if (item == Items.AIR) continue;
            int count = d.min() + (d.max() > d.min() ? context.getRandom().nextInt(d.max() - d.min() + 1) : 0);
            if (count > 0) loot.add(new ItemStack(item, count));
        }
        return loot;
    }

    @Override
    public Codec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
