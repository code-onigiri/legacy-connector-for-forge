package dev.modding.legacyconnector.core.scripts;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Item properties legacy scripts set ({@code <item>.maxStackSize = 16}, {@code .maxDamage}, {@code .displayName}).
 * On Forge 1.20.1, applies {@code maxStackSize} and {@code maxDamage} to {@link Item} fields and records display-name overrides,
 * and sets the legacy item's own field too, since legacy code reads it.
 */
public final class ScriptItemProperties {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Scripts");

    /** One property: the modern item, the legacy name and version (for the legacy field), the property and its value. */
    public record Property(String item, String version, String legacyName, String property, Object value) {}

    private static volatile Supplier<List<Property>> source;
    private static volatile List<Property> applied = List.of();
    private static final Map<Item, Component> DISPLAY_NAMES = new ConcurrentHashMap<>();
    private static final Field MAX_STACK_SIZE_FIELD = findField(Item.class, "maxStackSize", "f_41370_");
    private static final Field MAX_DAMAGE_FIELD = findField(Item.class, "maxDamage", "f_41371_");

    private ScriptItemProperties() {}

    /** The startup pass of a script runtime; asked once during common setup. */
    public static void source(Supplier<List<Property>> s) {
        source = s;
    }

    /** What the last startup pass applied (for reports). */
    public static List<Property> applied() {
        return applied;
    }

    /** Optional display name override set by a legacy script for {@code item}, or null. */
    public static Component displayNameOverride(Item item) {
        return item == null ? null : DISPLAY_NAMES.get(item);
    }

    public static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(ScriptItemProperties::applyAll);
    }

    public static void applyAll() {
        Supplier<List<Property>> s = source;
        if (s == null) return;
        List<Property> props;
        try {
            props = s.get();
        } catch (RuntimeException | LinkageError e) {
            LOG.error("Legacy script item properties could not be read", e);
            return;
        }
        if (props == null || props.isEmpty()) return;
        List<Property> done = new java.util.ArrayList<>();
        for (Property p : props) {
            ResourceLocation id = p.item() == null ? null : ResourceLocation.tryParse(p.item());
            Item item = id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id);
            if (item == Items.AIR) continue;
            if (apply(item, p)) {
                legacyField(p);
                done.add(p);
            }
        }
        applied = List.copyOf(done);
        LOG.info("Legacy script item properties: {} of {} applied", done.size(), props.size());
    }

    private static boolean apply(Item item, Property p) {
        Object v = p.value();
        switch (p.property()) {
            case "maxStackSize" -> {
                int size = Math.max(1, Math.min(64, toInt(v)));
                if (item.canBeDepleted() && size > 1) {
                    LOG.warn("Legacy script: {} has durability, so it keeps a stack size of 1 (maxStackSize {} not applied)", p.item(), size);
                    return false;
                }
                return setInt(MAX_STACK_SIZE_FIELD, item, size);
            }
            case "maxDamage" -> {
                int max = Math.max(0, toInt(v));
                boolean ok = setInt(MAX_DAMAGE_FIELD, item, max);
                if (ok && max > 0) setInt(MAX_STACK_SIZE_FIELD, item, 1);
                return ok;
            }
            case "displayName" -> {
                if (v == null) return false;
                DISPLAY_NAMES.put(item, Component.literal(String.valueOf(v)));
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    private static Field findField(Class<?> owner, String... names) {
        for (String n : names) {
            try {
                Field f = owner.getDeclaredField(n);
                f.setAccessible(true);
                return f;
            } catch (ReflectiveOperationException ignored) {}
        }
        return null;
    }

    private static boolean setInt(Field field, Object target, int value) {
        if (field == null) return false;
        try {
            field.setInt(target, value);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    private static void legacyField(Property p) {
        if (p.legacyName() == null || p.version() == null) return;
        String full = p.legacyName().indexOf(':') < 0 ? "minecraft:" + p.legacyName() : p.legacyName();
        String prop = p.property();
        if (!prop.equals("maxStackSize") && !prop.equals("maxDamage")) return;
        int value = toInt(p.value());
        try {
            if (p.version().startsWith("1.7")) {
                var item = dev.modding.legacyconnector.v1_7_10.bridge.ItemBridge.byName(full);
                if (item == null) return;
                if (prop.equals("maxStackSize")) item.setMaxStackSize(value);
                else item.setMaxDamage(value);
            } else if (p.version().startsWith("1.12")) {
                var item = legacyconnector.v1_12_2.net.minecraft.item.Item.getByNameOrId(full);
                if (item == null) return;
                if (prop.equals("maxStackSize")) item.setMaxStackSize(value);
                else item.setMaxDamage(value);
            }
        } catch (RuntimeException | LinkageError e) {
            // not a legacy item
        }
    }

    private static int toInt(Object v) {
        if (v instanceof Number n) return (int) Math.round(n.doubleValue());
        try {
            return v == null ? 0 : (int) Math.round(Double.parseDouble(String.valueOf(v)));
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
