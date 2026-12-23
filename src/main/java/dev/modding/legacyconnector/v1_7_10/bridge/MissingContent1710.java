package dev.modding.legacyconnector.v1_7_10.bridge;

import com.google.common.collect.ArrayListMultimap;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import legacyconnector.v1_7_10.cpw.mods.fml.common.event.FMLMissingMappingsEvent;
import legacyconnector.v1_7_10.cpw.mods.fml.common.event.FMLMissingMappingsEvent.MissingMapping;
import legacyconnector.v1_7_10.cpw.mods.fml.common.registry.GameRegistry;
import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import dev.modding.legacyconnector.core.MissingContent;

/** {@link MissingContent} for the mods hosted on the 1.7.10 shim. */
public final class MissingContent1710 implements MissingContent.Lane {
    private final Consumer<FMLMissingMappingsEvent> toMods;

    public MissingContent1710(Consumer<FMLMissingMappingsEvent> toMods) {
        this.toMods = toMods;
    }

    @Override
    public void collect(MissingContent.Names out) {
        for (Block block : BlockBridge.modBlocks()) {
            String name = BlockBridge.nameOf(block);
            var modern = block.mcc$modern;
            if (name != null && modern != null && BuiltInRegistries.BLOCK.getResourceKey(modern).isPresent()) {
                out.add(MissingContent.Kind.BLOCK, BuiltInRegistries.BLOCK.getKey(modern), name, 0);
            }
        }
        Set<Item> ours = Collections.newSetFromMap(new IdentityHashMap<>());
        ours.addAll(ItemBridge.modItems());
        for (var modern : BuiltInRegistries.ITEM) {
            var id = BuiltInRegistries.ITEM.getKey(modern);
            if (id.getNamespace().equals("minecraft")) continue;
            ItemStack stack = new ItemStack(modern);
            Item item = ItemBridge.legacyItemOf(stack);
            String name = item == null || !ours.contains(item) ? null : ItemBridge.nameOf(item);
            if (name != null) out.add(MissingContent.Kind.ITEM, id, name, item.isDamageable() ? 0 : ItemBridge.legacyDamage(item, stack));
        }
    }

    @Override
    public void ask(List<MissingContent.Missing> missing) {
        ArrayListMultimap<String, MissingMapping> byMod = ArrayListMultimap.create();
        Map<MissingContent.Missing, MissingMapping> asked = new IdentityHashMap<>();
        for (MissingContent.Missing m : missing) {
            MissingMapping mapping = new MissingMapping(m.kind == MissingContent.Kind.BLOCK ? GameRegistry.Type.BLOCK : GameRegistry.Type.ITEM, m.name, m.id);
            asked.put(m, mapping);
            byMod.put(m.name.substring(0, Math.max(0, m.name.indexOf(':'))), mapping);
        }
        toMods.accept(new FMLMissingMappingsEvent(byMod));
        asked.forEach((m, mapping) -> {
            m.target = mapping.getAction() == FMLMissingMappingsEvent.Action.REMAP ? mapping.getTarget() : null;
            m.handled = mapping.getAction() == FMLMissingMappingsEvent.Action.IGNORE || mapping.getAction() == FMLMissingMappingsEvent.Action.BLOCKONLY;
        });
    }

    @Override
    public net.minecraft.resources.ResourceLocation idOf(MissingContent.Kind kind, Object target, int meta) {
        if (kind == MissingContent.Kind.BLOCK) return BuiltInRegistries.BLOCK.getKey(BlockBridge.modernBlock((Block) target));
        ItemStack stack = ItemBridge.toModern((Item) target, 1, meta);
        return stack.isEmpty() ? null : BuiltInRegistries.ITEM.getKey(stack.getItem());
    }
}
