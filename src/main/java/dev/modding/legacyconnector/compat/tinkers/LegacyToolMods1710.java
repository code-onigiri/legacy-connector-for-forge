package dev.modding.legacyconnector.compat.tinkers;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase;
import legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import dev.modding.legacyconnector.v1_7_10.bridge.BlockBridge;
import dev.modding.legacyconnector.v1_7_10.bridge.EntityBridge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Runs the 1.7.10 Tinkers' Construct active tool modifiers ({@code ActiveToolMod}, registered by add-ons through
 * {@code TConstructRegistry.registerActiveToolMod}) for a native 1.21.1 tool. Called by the optional {@code tinkers_legacy_1710} stand-in,
 * whose modifier module ({@code tinkers_legacy_1710:legacy_modifier}, field {@code key}: the add-on's {@code ItemModifier} key) forwards the
 * native modifier hooks here; {@link FoundryTinkers1710} writes one such modifier for each add-on modifier the native mod has no counterpart of.
 *
 * <p>In 1.7.10 every active modifier sees every tool and acts when the tool's {@code InfiTool} tag holds its key. Each call therefore
 * passes a copy of the tool as a 1.7.10 stack whose {@code InfiTool} tag holds that one key at the modifier's level. The {@code ToolCore}
 * argument is null (a native tool is no 1.7.10 {@code ToolCore}); modifiers that need it throw, are logged once and skipped. What a
 * modifier writes to that copy does not reach the native tool. Modifiers that only change the tool's stats when applied
 * ({@code ItemModifier.modify}) have nothing to run here.
 */
public final class LegacyToolMods1710 {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector");
    private static final String REGISTRY = "tconstruct.library.TConstructRegistry";
    private static final Map<String, Method> METHODS = new ConcurrentHashMap<>();
    private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();

    private LegacyToolMods1710() {}

    /** {@code baseAttackDamage} and {@code attackDamage}: the melee damage after the modifiers (1.7.10 damage is whole half hearts). */
    public static float damage(String key, int level, ItemStack tool, LivingEntity attacker, Entity target, float baseDamage, float damage) {
        if (attacker == null || target == null) return damage;
        var view = view(tool, key, level);
        if (view == null) return damage;
        NBTTagCompound tags = view.getTagCompound();
        NBTTagCompound toolTags = tags.getCompoundTag("InfiTool");
        Object player = living(attacker);
        Object entity = EntityBridge.wrap(target);
        int base = Math.round(baseDamage);
        int current = Math.round(damage);
        int bonus = 0;
        for (Object mod : mods()) {
            if (call(mod, key, "baseAttackDamage", 8, base, current, null, tags, toolTags, view, player, entity) instanceof Integer i) bonus += i;
            if (call(mod, key, "attackDamage", 8, base, current, null, tags, toolTags, view, player, entity) instanceof Integer i) bonus += i;
        }
        return bonus == 0 ? damage : Math.max(0, damage + bonus);
    }

    /** {@code beforeBlockBreak} and {@code afterBlockBreak}, after the block is gone. */
    public static void afterBlockBreak(String key, int level, ItemStack tool, BlockState state, BlockPos pos, LivingEntity breaker) {
        if (breaker == null || pos == null) return;
        var view = view(tool, key, level);
        if (view == null) return;
        Object living = living(breaker);
        Object block = BlockBridge.legacyBlock(state);
        for (Object mod : mods()) {
            call(mod, key, "afterBlockBreak", 7, null, view, block, pos.getX(), pos.getY(), pos.getZ(), living);
        }
    }

    /** {@code damageTool}: whether a modifier cancels the damage the tool is about to take. */
    public static boolean cancelsToolDamage(String key, int level, ItemStack tool, int amount, LivingEntity holder) {
        var view = view(tool, key, level);
        if (view == null) return false;
        Object living = holder == null ? null : living(holder);
        for (Object mod : mods()) {
            if (call(mod, key, "damageTool", 3, view, amount, living) instanceof Boolean b && b) return true;
        }
        return false;
    }

    /** {@code updateTool}: every tick while the tool is in an inventory. */
    public static void inventoryTick(String key, int level, ItemStack tool, Level world, Entity holder) {
        if (holder == null) return;
        var view = view(tool, key, level);
        if (view == null) return;
        Object legacyWorld = legacyconnector.v1_7_10.net.minecraft.world.World.mcc$wrap(world);
        Object entity = EntityBridge.wrap(holder);
        for (Object mod : mods()) {
            call(mod, key, "updateTool", 4, null, view, legacyWorld, entity);
        }
    }

    private static Object living(LivingEntity e) {
        return EntityBridge.wrap(e) instanceof EntityLivingBase l ? l : null;
    }

    /** A 1.7.10 copy of the tool whose {@code InfiTool} tag holds the modifier key at its level, as 1.7.10 tools store it. */
    static legacyconnector.v1_7_10.net.minecraft.item.ItemStack view(ItemStack tool, String key, int level) {
        if (tool == null || tool.isEmpty() || key == null || key.isEmpty()) return null;
        var view = legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$wrap(tool.copy());
        if (view == null) return null;
        NBTTagCompound tag = view.getTagCompound() == null ? new NBTTagCompound() : view.getTagCompound();
        NBTTagCompound infi = tag.getCompoundTag("InfiTool");
        infi.setInteger(key, Math.max(1, level));
        tag.setTag("InfiTool", infi);
        view.setTagCompound(tag);
        return view;
    }

    /** {@code TConstructRegistry.activeModifiers}, or empty without a 1.7.10 Tinkers' Construct library. */
    @SuppressWarnings("unchecked")
    static List<Object> mods() {
        try {
            Class<?> registry = Class.forName(REGISTRY, true, Thread.currentThread().getContextClassLoader());
            Field f = registry.getField("activeModifiers");
            Object list = f.get(null);
            return list instanceof List<?> l ? List.copyOf((List<Object>) l) : List.of();
        } catch (ClassNotFoundException e) {
            return List.of();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            if (FAILED.add("registry")) LOG.warn("Legacy Connector: the 1.7.10 Tinkers' Construct active modifiers could not be read: {}", e.toString());
            return List.of();
        }
    }

    private static Object call(Object mod, String key, String method, int arity, Object... args) {
        Method m = METHODS.computeIfAbsent(mod.getClass().getName() + "#" + method + "/" + arity, k -> find(mod.getClass(), method, arity));
        if (m == null) return null;
        try {
            return m.invoke(mod, args);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause() == null ? e : e.getCause();
            if (cause instanceof VirtualMachineError fatal) throw fatal;
            if (FAILED.add(mod.getClass().getName() + "#" + method)) {
                LOG.warn("Legacy Connector: the 1.7.10 Tinkers' Construct active modifier {} failed in {} on a native tool (modifier '{}'; logged once, "
                        + "the native hook goes on without it): {}", mod.getClass().getName(), method, key, cause.toString());
            }
            return null;
        } catch (IllegalAccessException | IllegalArgumentException e) {
            if (FAILED.add(mod.getClass().getName() + "#" + method)) {
                LOG.warn("Legacy Connector: cannot call {} of the 1.7.10 active modifier {}: {}", method, mod.getClass().getName(), e.toString());
            }
            return null;
        }
    }

    private static Method find(Class<?> type, String name, int arity) {
        for (Method m : type.getMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == arity && !m.isBridge()) {
                try {
                    m.setAccessible(true);
                } catch (RuntimeException ignored) {
                    // public method of a public type: callable as is
                }
                return m;
            }
        }
        return null;
    }
}
