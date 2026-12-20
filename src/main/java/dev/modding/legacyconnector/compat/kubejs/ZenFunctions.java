package dev.modding.legacyconnector.compat.kubejs;

import dev.latvian.mods.rhino.Context;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import dev.modding.legacyconnector.core.scripts.ScriptFunctions;
import dev.modding.legacyconnector.core.scripts.ScriptStacks;

/**
 * The functions one run of the translated scripts handed over ({@link ZenChanges#functions}), answering {@link ScriptFunctions}: each call
 * runs the function with a context of the calling thread and a runtime whose changes are thrown away, converts modern stacks to the
 * script's {@code IItemStack} (the name, metadata and tag its version spells) and the result back. A function that fails is logged once
 * and answers as if it were not there.
 */
final class ZenFunctions implements ScriptFunctions.Runner {
    /** Script code of all runs is called one at a time: the scopes are not made for threads. */
    private static final Object LOCK = new Object();

    private final LegacyZen zen;
    private final Map<String, ZenChanges.Handed> functions;
    private final Supplier<Context> contexts;
    private final Set<String> failed = ConcurrentHashMap.newKeySet();

    ZenFunctions(LegacyZen zen, Map<String, ZenChanges.Handed> functions, Supplier<Context> contexts) {
        this.zen = zen;
        this.functions = Map.copyOf(functions);
        this.contexts = contexts;
    }

    int size() {
        return functions.size();
    }

    /** The script's view of a modern stack; null for an empty one (CraftTweaker handed null for an empty slot). */
    static ZItem item(String version, ItemStack stack) {
        ScriptStacks.LegacyStack l = ScriptStacks.legacy(version, stack);
        if (l == null) return null;
        return new ZItem(version, l.name(), l.meta(), l.count(), l.tag(), null, Map.of());
    }

    /** The modern stack a function's result names, or empty. */
    private static ItemStack modern(String version, Object result) {
        Object r = Z.norm(result);
        if (r instanceof ZItem.Weighted w) r = w.item();
        if (!(r instanceof ZItem i) || i.amount <= 0) return ItemStack.EMPTY;
        Map<String, Object> tag = i.tag instanceof Map<?, ?> m ? ZGlobals.plainMap(m) : null;
        ItemStack s = ScriptStacks.stack(version, i.name, Math.max(0, i.meta), tag);
        if (s == null || s.isEmpty()) return ItemStack.EMPTY;
        s.setCount(Math.min(i.amount, Math.max(1, s.getMaxStackSize())));
        return s;
    }

    private Object call(String key, String kind, java.util.function.Function<String, List<Object>> args) throws ScriptFunctions.Unknown {
        ZenChanges.Handed h = functions.get(key);
        if (h == null || !kinds(kind).contains(h.kind())) throw new ScriptFunctions.Unknown();
        synchronized (LOCK) {
            try {
                Context cx = contexts.get();
                Z z = Z.detached(zen, h, cx);
                return z.callFunction(h.function(), args.apply(h.version()));
            } catch (RuntimeException | StackOverflowError e) {
                if (failed.add(key)) zen.host().log("error", key + ": script function failed: " + e.getMessage());
                throw new ScriptFunctions.Unknown();
            }
        }
    }

    private static Set<String> kinds(String kind) {
        return kind.equals("transform") ? Set.of("transform", "transformNew") : Set.of(kind);
    }

    @Override
    public ItemStack recipe(String key, ItemStack output, Map<String, ItemStack> marked, Player player) throws ScriptFunctions.Unknown {
        String[] version = new String[1];
        Object r = call(key, "recipe", v -> {
            version[0] = v;
            Map<String, Object> ins = new LinkedHashMap<>();
            marked.forEach((mark, stack) -> ins.put(mark, item(v, stack)));
            List<Object> a = new ArrayList<>();
            a.add(item(v, output));
            a.add(ins);
            a.add(new ZLive.ZCraftingInfo(player, player == null ? null : player.level()));
            return a;
        });
        return Z.norm(r) == null ? null : modern(version[0], r);
    }

    @Override
    public void action(String key, ItemStack output, Player player) throws ScriptFunctions.Unknown {
        call(key, "action", v -> {
            List<Object> a = new ArrayList<>();
            a.add(item(v, output));
            a.add(new ZLive.ZCraftingInfo(player, player == null ? null : player.level()));
            a.add(ZLive.entity(player));
            return a;
        });
    }

    @Override
    public ItemStack transform(String key, ItemStack stack, Player player) throws ScriptFunctions.Unknown {
        ZenChanges.Handed h = functions.get(key);
        boolean old = h != null && h.kind().equals("transform");
        String[] version = new String[1];
        Object r = call(key, "transform", v -> {
            version[0] = v;
            List<Object> a = new ArrayList<>();
            a.add(item(v, stack));
            if (old) a.add(ZLive.entity(player)); // IItemTransformer: transform(item, player); IItemTransformerNew: transform(item)
            return a;
        });
        return modern(version[0], r);
    }

    @Override
    public boolean condition(String key, ItemStack stack) throws ScriptFunctions.Unknown {
        Object r = call(key, "condition", v -> {
            List<Object> a = new ArrayList<>();
            a.add(item(v, stack));
            return a;
        });
        return Z.truthyStatic(r);
    }

    @Override
    public String tooltip(String key, ItemStack stack) throws ScriptFunctions.Unknown {
        Object r = Z.norm(call(key, "tooltip", v -> {
            List<Object> a = new ArrayList<>();
            a.add(item(v, stack));
            return a;
        }));
        return r == null ? null : Z.str(r);
    }

    @Override
    public ItemStack drop(String key, LivingEntity entity, DamageSource source) throws ScriptFunctions.Unknown {
        String[] version = new String[1];
        Object r = call(key, "drop", v -> {
            version[0] = v;
            List<Object> a = new ArrayList<>();
            a.add(ZLive.entity(entity));
            a.add(new ZLive.ZLiveDamage(source));
            return a;
        });
        return modern(version[0], r);
    }
}
