package dev.modding.legacyconnector.v1_12_2.bridge;

import com.mojang.serialization.Dynamic;
import dev.modding.legacyconnector.core.LegacyText;
import java.util.List;
import legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;

/** Entity data embedded in 1.12.2 spawners. Forge 1.20.1 still uses the pre-component equipment format. */
final class PlacedData1122 {
    private static final int VERSION_1_12_2 = 1343;
    private static final List<String> ITEMS = List.of("HandItems", "ArmorItems", "Items", "Inventory", "Item", "SaddleItem", "ArmorItem", "DecorItem", "FireworksItem");

    private PlacedData1122() {}

    private static EntityType<?> vanilla(CompoundTag tag) {
        String id = tag.getString("id");
        ResourceLocation key = id.isEmpty() ? null : ResourceLocation.tryParse(Registries1122.modernEntityId(id));
        return key != null && key.getNamespace().equals("minecraft") ? BuiltInRegistries.ENTITY_TYPE.getOptional(key).orElse(null) : null;
    }

    static CompoundTag entity(CompoundTag old) {
        EntityType<?> type = vanilla(old);
        if (type == null) return old;
        CompoundTag copy = old.copy();
        copy.putString("id", Registries1122.legacyEntityKey(type).toString());
        var fixed = DataFixers.getDataFixer().update(References.ENTITY, new Dynamic<Tag>(NbtOps.INSTANCE, copy),
                VERSION_1_12_2, SharedConstants.getCurrentVersion().getDataVersion().getVersion());
        CompoundTag out = (CompoundTag) fixed.getValue();
        out.putString("id", EntityType.getKey(type).toString());
        return out;
    }

    static CompoundTag oldEntity(CompoundTag now) {
        EntityType<?> type = vanilla(now);
        if (type == null) return now;
        CompoundTag out = now.copy();
        out.putString("id", Registries1122.legacyEntityKey(type).toString());
        if (out.contains("CustomName", Tag.TAG_STRING)) {
            try {
                Component name = Component.Serializer.fromJson(out.getString("CustomName"));
                if (name != null) out.putString("CustomName", LegacyText.of(name));
            } catch (com.google.gson.JsonParseException ignored) {
                // Already a plain 1.12 name.
            }
        }
        for (String key : ITEMS) {
            if (out.get(key) instanceof CompoundTag one) out.put(key, oldItem(one));
            else if (out.get(key) instanceof ListTag list && list.getElementType() == Tag.TAG_COMPOUND) {
                for (int i = 0; i < list.size(); i++) list.set(i, oldItem(list.getCompound(i)));
            }
        }
        ListTag riders = out.getList("Passengers", Tag.TAG_COMPOUND);
        for (int i = 0; i < riders.size(); i++) riders.set(i, oldEntity(riders.getCompound(i)));
        return out;
    }

    private static CompoundTag oldItem(CompoundTag now) {
        ItemStack held = ItemStack.of(now);
        if (held.isEmpty()) return now;
        CompoundTag out = Stacks1122.fromModern(held).writeToNBT(new NBTTagCompound()).mcc$modern();
        if (now.contains("Slot")) out.put("Slot", now.get("Slot"));
        return out;
    }
}
