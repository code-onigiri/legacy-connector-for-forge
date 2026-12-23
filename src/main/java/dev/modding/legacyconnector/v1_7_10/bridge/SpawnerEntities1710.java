package dev.modding.legacyconnector.v1_7_10.bridge;

import java.util.function.UnaryOperator;
import legacyconnector.v1_7_10.net.minecraft.entity.SharedMonsterAttributes;
import legacyconnector.v1_7_10.net.minecraft.entity.ai.attributes.RangedAttribute;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound;
import legacyconnector.v1_7_10.net.minecraft.potion.PotionEffect;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;

/**
 * The data a 1.7.10 spawner spawned its mob with ({@code Properties} of a spawn entry: held items and armour, a name, health, effects, what kind of
 * skeleton or horse it is) in the form the game's spawner makes the mob from. A mod's own mob gets the data as it is and reads it itself.
 */
public final class SpawnerEntities1710 {
    private SpawnerEntities1710() {}

    /** The entity as the modern spawn data names it: its id and its data. */
    public static CompoundTag entity(EntityType<?> type, CompoundTag properties) {
        CompoundTag out = properties == null ? new CompoundTag() : properties.copy();
        out.putString("id", EntityType.getKey(kind(type, out)).toString());
        if (!EntityType.getKey(type).getNamespace().equals("minecraft")) return out;
        if (out.contains("CustomName", Tag.TAG_STRING)) {
            String name = out.getString("CustomName");
            if (name.isEmpty()) out.remove("CustomName");
            else out.putString("CustomName", Component.Serializer.toJson(Component.literal(name)));
        }
        if (out.contains("HealF", Tag.TAG_ANY_NUMERIC)) {
            out.putFloat("Health", out.getFloat("HealF"));
            out.remove("HealF");
        }
        if (out.contains("Equipment", Tag.TAG_LIST)) {
            // held, feet, legs, chest, head
            ListTag old = out.getList("Equipment", Tag.TAG_COMPOUND), hands = new ListTag(), armour = new ListTag();
            hands.add(item(old.getCompound(0)));
            hands.add(new CompoundTag());
            for (int i = 1; i <= 4; i++) armour.add(item(old.getCompound(i)));
            out.put("HandItems", hands);
            out.put("ArmorItems", armour);
            out.remove("Equipment");
        }
        if (out.contains("DropChances", Tag.TAG_LIST)) {
            ListTag old = out.getList("DropChances", Tag.TAG_FLOAT), hands = new ListTag(), armour = new ListTag();
            for (int i = 0; i < 6; i++) (i < 2 ? hands : armour).add(FloatTag.valueOf(i == 1 || i > old.size() ? 0.085F : old.getFloat(Math.max(0, i - 1))));
            out.put("HandDropChances", hands);
            out.put("ArmorDropChances", armour);
            out.remove("DropChances");
        }
        list(out, "Attributes", "attributes", SpawnerEntities1710::attribute);
        list(out, "ActiveEffects", "active_effects", SpawnerEntities1710::effect);
        return out;
    }

    /** The kinds of one mob that are entities of their own since. */
    private static EntityType<?> kind(EntityType<?> type, CompoundTag data) {
        if (type == EntityType.SKELETON && data.getByte("SkeletonType") == 1) return EntityType.WITHER_SKELETON;
        if (type == EntityType.ZOMBIE && data.getBoolean("IsVillager")) return EntityType.ZOMBIE_VILLAGER;
        if (type != EntityType.HORSE) return type;
        return switch (data.getInt("Type")) {
            case 1 -> EntityType.DONKEY;
            case 2 -> EntityType.MULE;
            case 3 -> EntityType.ZOMBIE_HORSE;
            case 4 -> EntityType.SKELETON_HORSE;
            default -> type;
        };
    }

    private static void list(CompoundTag entity, String old, String now, UnaryOperator<CompoundTag> form) {
        if (!entity.contains(old, Tag.TAG_LIST)) return;
        ListTag from = entity.getList(old, Tag.TAG_COMPOUND), to = new ListTag();
        for (int i = 0; i < from.size(); i++) {
            CompoundTag made = form.apply(from.getCompound(i));
            if (made != null) to.add(made);
        }
        entity.remove(old);
        entity.put(now, to);
    }

    private static CompoundTag item(CompoundTag old) {
        ItemStack stack = old.isEmpty() ? null : ItemStack.loadItemStackFromNBT(new NBTTagCompound(old.copy()));
        var modern = stack == null ? null : ItemStack.mcc$toModern(stack);
        return modern == null || modern.isEmpty() ? new CompoundTag() : modern.save(new CompoundTag());
    }

    private static CompoundTag attribute(CompoundTag old) {
        var attribute = SharedMonsterAttributes.mcc$modern(new RangedAttribute(old.getString("Name"), 0.0D, 0.0D, Double.MAX_VALUE));
        if (attribute == null) return null;
        CompoundTag out = new CompoundTag();
        out.putString("id", net.minecraft.core.registries.BuiltInRegistries.ATTRIBUTE.getKey(attribute).toString());
        out.putDouble("base", old.getDouble("Base"));
        return out;
    }

    private static CompoundTag effect(CompoundTag old) {
        PotionEffect effect = PotionEffect.readCustomPotionEffectFromNBT(new NBTTagCompound(old));
        var modern = effect == null ? null : effect.mcc$modern();
        return modern == null ? null : modern.save(new CompoundTag());
    }
}
