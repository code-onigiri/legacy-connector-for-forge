package dev.modding.legacyconnector.compat.nei;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import legacyconnector.v1_7_10.codechicken.nei.NEIServerUtils;
import legacyconnector.v1_7_10.codechicken.nei.PositionedStack;
import legacyconnector.v1_7_10.codechicken.nei.recipe.TemplateRecipeHandler;
import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraft.item.crafting.FurnaceRecipes;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Legacy mods' own one-in, one-out machines. A mod with a special furnace, oven or grinder often copied vanilla's {@code FurnaceRecipes}:
 * a class keeping its one instance, a map from input (stack, item or block) to result and a {@code (ItemStack) -> ItemStack} lookup. A mod
 * that ships no NEI handler had its machines' recipes only in its manual; each such machine becomes an NEI handler here (and through the
 * NEI bridge a JEI or EMI category), its machine the mod's block named after the class ("FrozenFurnaceRecipes": the Frozen Furnace).
 * Recipes several machines of the mod share show once, with all of those machines (as for the mods' own crafting tables).
 */
public final class LegacyMachineRecipes {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/MachineRecipes");
    /** {@code (ItemStack) -> ItemStack}, under any package. */
    private static final Pattern LOOKUP = Pattern.compile("\\(L[^;]*/item/ItemStack;\\)L[^;]*/item/ItemStack;");

    private LegacyMachineRecipes() {}

    /** Whether a class looks like a furnace-style recipe holder: its own instance, a map field and an {@code (ItemStack) -> ItemStack} lookup. */
    static boolean looksLikeMachine(byte[] bytes) {
        boolean[] seen = new boolean[4]; // own instance, map, lookup, interface/abstract
        String[] self = new String[1];
        new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
                self[0] = "L" + name + ";";
                if ((access & (Opcodes.ACC_INTERFACE | Opcodes.ACC_ABSTRACT)) != 0) seen[3] = true;
            }

            @Override
            public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
                if ((access & Opcodes.ACC_STATIC) != 0 && descriptor.equals(self[0])) seen[0] = true;
                if (descriptor.equals("Ljava/util/Map;") || descriptor.equals("Ljava/util/HashMap;") || descriptor.equals("Ljava/util/LinkedHashMap;")) seen[1] = true;
                return null;
            }

            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                if ((access & Opcodes.ACC_STATIC) != 0 && descriptor.equals("()" + self[0])) seen[0] = true;
                if (LOOKUP.matcher(descriptor).matches()) seen[2] = true;
                return null;
            }
        }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        return seen[0] && seen[1] && seen[2] && !seen[3];
    }

    /** One recipe: what goes in and what comes out. */
    record Pair(ItemStack input, ItemStack output) {}

    /**
     * Registers the machines among the given holder classes: those of mods that ship no NEI handler of their own (a mod that does shows
     * its machines there), grouped by mod so recipes its machines share show once.
     */
    static void register(List<Class<?>> holders, java.util.Set<Object> modsWithHandlers, List<String> found) {
        Map<Object, List<Class<?>>> byMod = new LinkedHashMap<>();
        for (Class<?> type : holders) {
            Object mod = modOf(type);
            if (modsWithHandlers.contains(mod)) continue;
            byMod.computeIfAbsent(mod, k -> new ArrayList<>()).add(type);
        }
        for (List<Class<?>> machines : byMod.values()) {
            Map<String, Pair> byKey = new LinkedHashMap<>();
            Map<String, List<Class<?>>> where = new HashMap<>();
            for (Class<?> type : machines) {
                List<Pair> pairs;
                try {
                    pairs = read(type);
                } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                    LOG.debug("Machine recipes of {} could not be read: {}", type.getName(), e.toString());
                    continue;
                }
                for (Pair p : pairs) {
                    String key = key(p);
                    byKey.putIfAbsent(key, p);
                    List<Class<?>> in = where.computeIfAbsent(key, k -> new ArrayList<>());
                    if (!in.contains(type)) in.add(type);
                }
            }
            Map<List<Class<?>>, List<Pair>> groups = new LinkedHashMap<>();
            for (var e : byKey.entrySet()) groups.computeIfAbsent(where.get(e.getKey()), k -> new ArrayList<>()).add(e.getValue());
            for (var g : groups.entrySet()) {
                Handler h = new Handler(List.copyOf(g.getKey()), List.copyOf(g.getValue()));
                NeiBridge.registerCraftingHandler(h);
                found.add(NeiBridge.keyName(h) + " (" + g.getValue().size() + " recipes, machine)");
            }
        }
    }

    /** The mod a class belongs to: its module, else its class loader. */
    static Object modOf(Class<?> type) {
        return type.getModule().isNamed() ? type.getModule() : type.getClassLoader();
    }

    /** The holder's recipes: every map of its instance (or its static maps) from an input to a result stack, vanilla's own list left out. */
    private static List<Pair> read(Class<?> type) throws ReflectiveOperationException {
        Object instance = null;
        for (Field f : type.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers()) && f.getType() == type) {
                f.setAccessible(true);
                instance = f.get(null);
                if (instance != null) break;
            }
        }
        if (instance == null) {
            for (Method m : type.getDeclaredMethods()) {
                if (Modifier.isStatic(m.getModifiers()) && m.getParameterCount() == 0 && m.getReturnType() == type) {
                    m.setAccessible(true);
                    instance = m.invoke(null);
                    if (instance != null) break;
                }
            }
        }
        Map<?, ?> vanilla = null;
        try {
            vanilla = FurnaceRecipes.smelting().getSmeltingList();
        } catch (RuntimeException | LinkageError e) {
            // no vanilla list to compare with
        }
        List<Pair> out = new ArrayList<>();
        for (Field f : type.getDeclaredFields()) {
            if (!Map.class.isAssignableFrom(f.getType())) continue;
            boolean isStatic = Modifier.isStatic(f.getModifiers());
            if (!isStatic && instance == null) continue;
            f.setAccessible(true);
            if (!(f.get(isStatic ? null : instance) instanceof Map<?, ?> map) || map.isEmpty() || map == vanilla) continue;
            for (var e : new ArrayList<>(map.entrySet())) {
                if (e.getValue() instanceof ItemStack result) {
                    ItemStack input = input(e.getKey(), -1);
                    if (input != null && result.getItem() != null) out.add(new Pair(input, result));
                } else if (e.getValue() instanceof Map<?, ?> byMeta) {
                    // an input item's results by damage value
                    for (var m : new ArrayList<>(byMeta.entrySet())) {
                        if (!(m.getKey() instanceof Integer meta) || !(m.getValue() instanceof ItemStack result)) continue;
                        ItemStack input = input(e.getKey(), meta);
                        if (input != null && result.getItem() != null) out.add(new Pair(input, result));
                    }
                }
            }
        }
        return out;
    }

    /** A map key as an input stack: a stack, an item or a block (any damage value, unless one is given). */
    private static ItemStack input(Object key, int meta) {
        Item item = null;
        if (key instanceof ItemStack s) {
            if (s.getItem() == null) return null;
            if (meta < 0) return s;
            item = s.getItem();
        } else if (key instanceof Item i) {
            item = i;
        } else if (key instanceof Block b) {
            item = Item.getItemFromBlock(b);
        }
        if (item == null) return null;
        return new ItemStack(item, 1, meta < 0 ? legacyconnector.v1_7_10.net.minecraftforge.oredict.OreDictionary.WILDCARD_VALUE : meta);
    }

    private static String key(Pair p) {
        return stackKey(p.input()) + "=" + stackKey(p.output()) + "x" + ItemStack.mcc$get$stackSize(p.output());
    }

    private static String stackKey(ItemStack st) {
        return st.getItem() == null ? "-" : System.identityHashCode(st.getItem()) + ":" + st.getItemDamage();
    }

    /** A machine's name from its recipe class ("FrozenFurnaceRecipes": "Frozen Furnace"). */
    static String machineName(Class<?> type) {
        String simple = type.getSimpleName().replaceAll("(?i)(recipes?|manager|handler|registry|crafting)+$", "");
        String words = simple.replaceAll("([a-z0-9])([A-Z])", "$1 $2").trim();
        if (!words.isEmpty()) words = Character.toUpperCase(words.charAt(0)) + words.substring(1);
        return words.isEmpty() ? type.getSimpleName() : words;
    }

    /** An NEI handler over the recipes one set of a mod's machines share (one machine, or several that all make them). */
    public static final class Handler extends TemplateRecipeHandler implements NeiBridge.Owned {
        private static final String TEXTURE = "textures/gui/container/furnace.png";
        private static final Map<Class<?>, java.util.Optional<net.minecraft.world.item.ItemStack>> STATIONS = new java.util.concurrent.ConcurrentHashMap<>();
        final List<Class<?>> machines;
        final List<Pair> pairs;
        private List<net.minecraft.world.item.ItemStack> stations;

        Handler(List<Class<?>> machines, List<Pair> pairs) {
            this.machines = machines;
            this.pairs = pairs;
        }

        @Override
        public Class<?> mcc$ownerClass() {
            return machines.get(0);
        }

        @Override
        public String mcc$ownerPart() {
            if (machines.size() == 1) return null;
            List<String> names = new ArrayList<>();
            for (Class<?> c : machines) names.add(c.getSimpleName());
            return String.join("+", names);
        }

        /** The block each machine class is named after (a class no block is named after is not a machine's). */
        @Override
        public List<net.minecraft.world.item.ItemStack> mcc$stations() {
            if (stations != null) return stations;
            List<net.minecraft.world.item.ItemStack> out = new ArrayList<>();
            java.util.Set<net.minecraft.world.item.Item> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
            for (Class<?> c : machines) {
                net.minecraft.world.item.ItemStack st = STATIONS.computeIfAbsent(c, k -> java.util.Optional.ofNullable(
                        NeiBridge.station(k, machineName(k), k.getSimpleName()))).orElse(null);
                if (st != null && seen.add(st.getItem())) out.add(st);
            }
            return stations = List.copyOf(out);
        }

        @Override
        public TemplateRecipeHandler newInstance() {
            return new Handler(machines, pairs);
        }

        @Override
        public String getRecipeName() {
            return machineName(machines.get(0));
        }

        @Override
        public String getGuiTexture() {
            return TEXTURE;
        }

        @Override
        public String getOverlayIdentifier() {
            return "legacyconnector_machine_" + NeiBridge.keyName(this).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_");
        }

        @Override
        public void loadCraftingRecipes(String outputId, Object... results) {
            if (getOverlayIdentifier().equals(outputId)) {
                for (Pair p : pairs) arecipes.add(new Cached(p));
            } else if ("item".equals(outputId) && results.length > 0 && results[0] instanceof ItemStack wanted) {
                for (Pair p : pairs) if (NEIServerUtils.areStacksSameTypeCrafting(p.output(), wanted)) arecipes.add(new Cached(p));
            }
        }

        @Override
        public void loadUsageRecipes(String inputId, Object... ingredients) {
            if (!"item".equals(inputId) || ingredients.length == 0 || !(ingredients[0] instanceof ItemStack used)) return;
            for (Pair p : pairs) if (NEIServerUtils.areStacksSameTypeCrafting(p.input(), used)) arecipes.add(new Cached(p));
        }

        @Override
        public void drawExtras(int recipe) {
            drawProgressBar(74, 23, 176, 14, 24, 16, 48, 0);
        }

        /** As vanilla's furnace shows it: the input above the fuel slot, the result to the right of the arrow. */
        final class Cached extends CachedRecipe {
            final PositionedStack input;
            final PositionedStack result;

            Cached(Pair p) {
                input = new PositionedStack(p.input(), 51, 6, true);
                input.setMaxSize(1);
                result = new PositionedStack(p.output(), 111, 24, false);
            }

            @Override
            public List<PositionedStack> getIngredients() {
                return getCycledIngredients(cycleticks / 48, List.of(input));
            }

            @Override
            public PositionedStack getResult() {
                return result;
            }
        }
    }
}
