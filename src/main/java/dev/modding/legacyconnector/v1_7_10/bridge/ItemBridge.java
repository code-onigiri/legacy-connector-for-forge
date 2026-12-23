package dev.modding.legacyconnector.v1_7_10.bridge;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import legacyconnector.v1_7_10.net.minecraft.item.ItemBlock;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound;
import legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagList;
import legacyconnector.v1_7_10.net.minecraft.util.RegistryNamespaced;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import dev.modding.legacyconnector.core.Ids;
import dev.modding.legacyconnector.core.data.CompatComponents;
import dev.modding.legacyconnector.core.flatten.VanillaFlattening;
import dev.modding.legacyconnector.core.registry.LegacyRegistrar;
import dev.modding.legacyconnector.v1_7_10.LegacyModContainer1710;
import dev.modding.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter;
import dev.modding.legacyconnector.v1_7_10.adapter.LegacyBlockItemAdapter;
import dev.modding.legacyconnector.v1_7_10.adapter.LegacyItemAdapter;
import dev.modding.legacyconnector.v1_7_10.adapter.LegacyItemHolder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Item identity and metadata translation.
 *
 * <p><b>Metadata flattening.</b> 1.7.10 used the damage value for two unrelated things: tool wear and item
 * subtypes ({@code dye:4} is lapis). Modern Minecraft has neither subtypes nor numeric damage-as-id, so - like the
 * vanilla 1.13 flattening - every subtype a legacy item reports through {@code getSubItems} becomes its own modern
 * item ({@code mymod:gem}, {@code mymod:gem_1}, ...). That makes tags, recipes, JEI and every modern system see
 * them as distinct items. Tool wear maps to the {@code DAMAGE} component, and unexpected subtype values that were
 * never registered ride along in the {@code legacyconnector:legacy_meta} component.</p>
 */
public final class ItemBridge {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Items");
    private static final int FIRST_MOD_ID = 4096;
    /**
     * Numeric ids of items with no 1.7.10 equivalent (modern vanilla content such as the beehive, other modern mods' items) are
     * this base plus the item's modern registry id, which the server syncs to clients: the same on both sides, and resolved
     * back by {@link #byId}. 1.7.10 code passes items around by number (Thaumcraft's Thaumometer sends Item.getIdFromItem of a
     * scanned block to the server and reads Item.getItemById back); -1 gave a null item, which Thaumcraft then registered
     * aspects for and dereferenced on every later scan.
     */
    private static final int MODERN_ID_BASE = 20000;

    private static final CaseIndexedMap<Item> BY_NAME = new CaseIndexedMap<>();
    /** Modern item -> legacy wrapper answers of legacyOfModern; cleared whenever a name is indexed. */
    private static final Map<net.minecraft.world.item.Item, Item> LEGACY_OF_MODERN = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Map<Item, String> NAMES = new IdentityHashMap<>();
    private static final Map<Integer, Item> BY_ID = new HashMap<>();
    private static final Map<Item, Integer> IDS = new IdentityHashMap<>();
    private static final Map<Block, Item> BLOCK_ITEMS = new IdentityHashMap<>();
    private static final Map<Item, Block> ITEM_BLOCKS = new IdentityHashMap<>();
    /** modern vanilla item -> {legacy wrapper, meta}, built on first use ({@link #buildVanillaReverse}) and read-only afterwards. */
    private static volatile Map<net.minecraft.world.item.Item, Object[]> vanillaReverse;
    private static final List<Item> MOD_ITEMS = new ArrayList<>();
    private static final Map<String, ItemStack> CUSTOM_STACKS = new HashMap<>();
    /** The same stacks by lower-case name: GregTech looks up names nobody registered for every tooltip, and there are thousands of stacks. */
    private static final Map<String, ItemStack> CUSTOM_STACKS_ANY_CASE = new HashMap<>();
    private static int nextId = FIRST_MOD_ID;
    /** Item whose subtypes are being discovered; its stacks carry metadata in a placeholder. */
    private static Item discovering;

    private ItemBridge() {}

    /** The registered objects, copied under the registry lock: other threads register items while a tab or JEI iterates. */
    private static synchronized List<Object> snapshot() {
        return new ArrayList<Object>(BY_NAME.values());
    }


    public static RegistryNamespaced legacyRegistry() {
        return new legacyconnector.v1_7_10.cpw.mods.fml.common.registry.FMLControlledNamespacedRegistry<Item>(ItemBridge::byName, o -> o instanceof Item i0 ? nameOf(i0) : null, ItemBridge::byId, o -> o instanceof Item i1 ? idOf(i1) : -1,
                () -> all().iterator(), ItemBridge::addDirect);
    }

    private static volatile boolean vanillaListed;

    /**
     * Every registered item, vanilla ones included. Vanilla wrappers are made on first use (the legacy Items class, a block's
     * item on {@link #fromBlock}), so a mod iterating the registry (MineTweaker's {@code <minecraft:dirt>} brackets) before
     * anything touched them saw only mod items: they are all made before the first iteration.
     */
    private static List<Object> all() {
        if (!vanillaListed) {
            ensureVanilla();
            for (Object o : BlockBridge.all()) {
                if (o instanceof Block b && b.mcc$vanilla != null) {
                    try {
                        fromBlock(b);
                    } catch (RuntimeException | LinkageError e) {
                        LOG.debug("No legacy item for vanilla block {}: {}", b, e.toString());
                    }
                }
            }
            vanillaListed = true;
        }
        return snapshot();
    }

    /**
     * {@code Item.itemRegistry.addObject(id, name, item)} by a mod while it loads (Fisk's Superheroes registers its slabs' items
     * so, after {@code registerBlock} with no item class): an ItemBlock of a block that has no item yet becomes that block's
     * item, any other new mod item is registered as through GameRegistry. Returns false for writes left to the default.
     */
    static synchronized boolean addDirect(String name, Object obj) {
        if (!(obj instanceof Item item) || NAMES.containsKey(item) || name == null) return false;
        try {
            if (item instanceof ItemBlock ib && ib.mcc$block() != null && BlockBridge.nameOf(ib.mcc$block()) != null && !BLOCK_ITEMS.containsKey(ib.mcc$block())) {
                Block block = ib.mcc$block();
                registerBlockItem(ib, block, BuiltInRegistries.BLOCK.getKey((net.minecraft.world.level.block.Block) block.mcc$modern), BlockBridge.nameOf(block));
                return true;
            }
            int colon = name.indexOf(':');
            String domain = colon < 0 ? null : name.substring(0, colon);
            if (item instanceof ItemBlock || domain != null && domain.equals("minecraft")) return false;
            // an unprefixed name written by a mod (MCreator's Item.itemRegistry.addObject(id, "Can", item)) belongs to that mod, as through GameRegistry
            if (domain == null && (LegacyModContainer1710.active() == null || byName("minecraft:" + name) != null)) return false; // a vanilla name is a swap
            register(item, name.substring(colon + 1), domain);
            return true;
        } catch (RuntimeException | LinkageError e) {
            LOG.warn("Could not register {} written directly to the item registry: {}", name, e.toString());
            return false;
        }
    }

    public static List<Item> modItems() {
        return Collections.unmodifiableList(MOD_ITEMS);
    }

    // ------------------------------------------------------------------ vanilla wrappers


    /** 1.7.10 runtime classes of vanilla items whose declared type is less specific (mods cast to these). */
    private static final Map<String, String> RUNTIME_CLASSES = Map.ofEntries(
            Map.entry("apple", "ItemFood"),
            Map.entry("baked_potato", "ItemFood"),
            Map.entry("bed", "ItemBed"),
            Map.entry("beef", "ItemFood"),
            Map.entry("boat", "ItemBoat"),
            Map.entry("book", "ItemBook"),
            Map.entry("bow", "ItemBow"),
            Map.entry("bread", "ItemFood"),
            Map.entry("brewing_stand", "ItemReed"),
            Map.entry("bucket", "ItemBucket"),
            Map.entry("cake", "ItemReed"),
            Map.entry("carrot", "ItemSeedFood"),
            Map.entry("carrot_on_a_stick", "ItemCarrotOnAStick"),
            Map.entry("cauldron", "ItemReed"),
            Map.entry("chainmail_boots", "ItemArmor"),
            Map.entry("chainmail_chestplate", "ItemArmor"),
            Map.entry("chainmail_helmet", "ItemArmor"),
            Map.entry("chainmail_leggings", "ItemArmor"),
            Map.entry("chest_minecart", "ItemMinecart"),
            Map.entry("chicken", "ItemFood"),
            Map.entry("coal", "ItemCoal"),
            Map.entry("command_block_minecart", "ItemMinecart"),
            Map.entry("comparator", "ItemReed"),
            Map.entry("cooked_beef", "ItemFood"),
            Map.entry("cooked_chicken", "ItemFood"),
            Map.entry("cooked_fished", "ItemFishFood"),
            Map.entry("cooked_porkchop", "ItemFood"),
            Map.entry("cookie", "ItemFood"),
            Map.entry("diamond_axe", "ItemAxe"),
            Map.entry("diamond_boots", "ItemArmor"),
            Map.entry("diamond_chestplate", "ItemArmor"),
            Map.entry("diamond_helmet", "ItemArmor"),
            Map.entry("diamond_hoe", "ItemHoe"),
            Map.entry("diamond_leggings", "ItemArmor"),
            Map.entry("diamond_pickaxe", "ItemPickaxe"),
            Map.entry("diamond_shovel", "ItemSpade"),
            Map.entry("diamond_sword", "ItemSword"),
            Map.entry("dye", "ItemDye"),
            Map.entry("egg", "ItemEgg"),
            Map.entry("enchanted_book", "ItemEnchantedBook"),
            Map.entry("ender_eye", "ItemEnderEye"),
            Map.entry("ender_pearl", "ItemEnderPearl"),
            Map.entry("experience_bottle", "ItemExpBottle"),
            Map.entry("filled_map", "ItemMap"),
            Map.entry("fire_charge", "ItemFireball"),
            Map.entry("firework_charge", "ItemFireworkCharge"),
            Map.entry("fireworks", "ItemFirework"),
            Map.entry("fish", "ItemFishFood"),
            Map.entry("fishing_rod", "ItemFishingRod"),
            Map.entry("flint_and_steel", "ItemFlintAndSteel"),
            Map.entry("flower_pot", "ItemReed"),
            Map.entry("furnace_minecart", "ItemMinecart"),
            Map.entry("glass_bottle", "ItemGlassBottle"),
            Map.entry("golden_apple", "ItemAppleGold"),
            Map.entry("golden_carrot", "ItemFood"),
            Map.entry("golden_axe", "ItemAxe"),
            Map.entry("golden_boots", "ItemArmor"),
            Map.entry("golden_chestplate", "ItemArmor"),
            Map.entry("golden_helmet", "ItemArmor"),
            Map.entry("golden_hoe", "ItemHoe"),
            Map.entry("golden_leggings", "ItemArmor"),
            Map.entry("golden_pickaxe", "ItemPickaxe"),
            Map.entry("golden_shovel", "ItemSpade"),
            Map.entry("golden_sword", "ItemSword"),
            Map.entry("hopper_minecart", "ItemMinecart"),
            Map.entry("iron_axe", "ItemAxe"),
            Map.entry("iron_boots", "ItemArmor"),
            Map.entry("iron_chestplate", "ItemArmor"),
            Map.entry("iron_door", "ItemDoor"),
            Map.entry("iron_helmet", "ItemArmor"),
            Map.entry("iron_hoe", "ItemHoe"),
            Map.entry("iron_leggings", "ItemArmor"),
            Map.entry("iron_pickaxe", "ItemPickaxe"),
            Map.entry("iron_shovel", "ItemSpade"),
            Map.entry("iron_sword", "ItemSword"),
            Map.entry("item_frame", "ItemHangingEntity"),
            Map.entry("lava_bucket", "ItemBucket"),
            Map.entry("lead", "ItemLead"),
            Map.entry("leather_boots", "ItemArmor"),
            Map.entry("leather_chestplate", "ItemArmor"),
            Map.entry("leather_helmet", "ItemArmor"),
            Map.entry("leather_leggings", "ItemArmor"),
            Map.entry("map", "ItemEmptyMap"),
            Map.entry("melon", "ItemFood"),
            Map.entry("melon_seeds", "ItemSeeds"),
            Map.entry("milk_bucket", "ItemBucketMilk"),
            Map.entry("minecart", "ItemMinecart"),
            Map.entry("mushroom_stew", "ItemSoup"),
            Map.entry("name_tag", "ItemNameTag"),
            Map.entry("nether_star", "ItemSimpleFoiled"),
            Map.entry("nether_wart", "ItemSeeds"),
            Map.entry("painting", "ItemHangingEntity"),
            Map.entry("poisonous_potato", "ItemFood"),
            Map.entry("porkchop", "ItemFood"),
            Map.entry("potato", "ItemSeedFood"),
            Map.entry("potion", "ItemPotion"),
            Map.entry("pumpkin_pie", "ItemFood"),
            Map.entry("pumpkin_seeds", "ItemSeeds"),
            Map.entry("record_11", "ItemRecord"),
            Map.entry("record_13", "ItemRecord"),
            Map.entry("record_blocks", "ItemRecord"),
            Map.entry("record_cat", "ItemRecord"),
            Map.entry("record_chirp", "ItemRecord"),
            Map.entry("record_far", "ItemRecord"),
            Map.entry("record_mall", "ItemRecord"),
            Map.entry("record_mellohi", "ItemRecord"),
            Map.entry("record_stal", "ItemRecord"),
            Map.entry("record_strad", "ItemRecord"),
            Map.entry("record_wait", "ItemRecord"),
            Map.entry("record_ward", "ItemRecord"),
            Map.entry("redstone", "ItemRedstone"),
            Map.entry("reeds", "ItemReed"),
            Map.entry("repeater", "ItemReed"),
            Map.entry("rotten_flesh", "ItemFood"),
            Map.entry("saddle", "ItemSaddle"),
            Map.entry("shears", "ItemShears"),
            Map.entry("sign", "ItemSign"),
            Map.entry("skull", "ItemSkull"),
            Map.entry("snowball", "ItemSnowball"),
            Map.entry("spawn_egg", "ItemMonsterPlacer"),
            Map.entry("spider_eye", "ItemFood"),
            Map.entry("stone_axe", "ItemAxe"),
            Map.entry("stone_hoe", "ItemHoe"),
            Map.entry("stone_pickaxe", "ItemPickaxe"),
            Map.entry("stone_shovel", "ItemSpade"),
            Map.entry("stone_sword", "ItemSword"),
            Map.entry("tnt_minecart", "ItemMinecart"),
            Map.entry("water_bucket", "ItemBucket"),
            Map.entry("wheat_seeds", "ItemSeeds"),
            Map.entry("wooden_axe", "ItemAxe"),
            Map.entry("wooden_door", "ItemDoor"),
            Map.entry("wooden_hoe", "ItemHoe"),
            Map.entry("wooden_pickaxe", "ItemPickaxe"),
            Map.entry("wooden_shovel", "ItemSpade"),
            Map.entry("wooden_sword", "ItemSword"),
            Map.entry("writable_book", "ItemWritableBook"),
            Map.entry("written_book", "ItemEditableBook"));

    /** The legacy runtime class for a vanilla item if it exists (hand-written or synthesized) and fits the declared type. */
    @SuppressWarnings("unchecked")
    private static <T extends Item> Class<? extends T> runtimeClass(String legacyName, Class<T> declared) {
        String simple = RUNTIME_CLASSES.get(legacyName);
        if (simple == null) return declared;
        for (String prefix : dev.modding.legacyconnector.compat.jdk.LegacyPrefixes.api1710("net.minecraft.item.")) {
            try {
                Class<?> c = Class.forName(prefix + simple, false, Item.class.getClassLoader());
                if (declared.isAssignableFrom(c) && !java.lang.reflect.Modifier.isAbstract(c.getModifiers())) return (Class<? extends T>) c;
            } catch (ClassNotFoundException | LinkageError ignored) {
                // not part of this modset's API
            }
        }
        return declared;
    }

    @SuppressWarnings("unchecked")
    public static synchronized <T extends Item> T vanilla(String legacyName, Class<T> type) {
        String full = legacyName.indexOf(':') < 0 ? "minecraft:" + legacyName : legacyName;
        Item existing = BY_NAME.get(full);
        if (existing != null) return (T) existing;
        int id = VanillaFlattening.itemId(full);
        try {
            Class<? extends T> cls = runtimeClass(full.substring(full.indexOf(':') + 1), type);
            Constructor<? extends T> c;
            try {
                c = cls.getConstructor(VanillaInfo.class);
            } catch (NoSuchMethodException e) {
                c = type.getConstructor(VanillaInfo.class);
            }
            T item = c.newInstance(new VanillaInfo(full, id, null));
            index(full, id, item);
            return item;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot create vanilla item wrapper " + type + " for " + legacyName, e);
        }
    }

    private static void index(String name, int id, Item item) {
        LEGACY_OF_MODERN.clear(); // a name now taken by another wrapper must not answer from the cache
        cacheGeneration++;
        BY_NAME.put(name, item);
        NAMES.put(item, name);
        if (id >= 0) {
            BY_ID.putIfAbsent(id, item);
            IDS.put(item, id);
            item.mcc$registeredIdPlusOne = id + 1;
        }
        cacheGeneration++;
        IdCache.invalidate();
    }

    /** Bumped whenever LEGACY_OF_MODERN is cleared: answers kept on modern items (perf.itemLookupCache) from before are stale. */
    private static volatile int cacheGeneration;

    /** A legacyOfModern answer kept on the modern item, valid while {@link #cacheGeneration} is unchanged. */
    private record KnownLegacy(int generation, Item item) {}

    /**
     * The modern item of a 1.7.10 vanilla name and damage: the game's own 1.12 upgrade tables, except where 1.7.10 differed from
     * 1.12 (beds had no colours and were red; 1.12 reads damage 0 as white).
     */
    public static net.minecraft.world.item.Item vanillaItem(String legacyName, int meta) {
        if ("bed".equals(legacyName) || "minecraft:bed".equals(legacyName)) return Items.RED_BED;
        return VanillaFlattening.item(legacyName, meta);
    }

    /** The item a vanilla item leaves behind when used up in crafting or fluid handling (bucket for the full buckets), null for none. */
    public static Item vanillaContainerItem(VanillaInfo info) {
        net.minecraft.world.item.Item modern = fixedModern(info, 0);
        if (modern == null) modern = vanillaItem(info.legacyName(), 0);
        if (modern == null || modern == Items.AIR) return null;
        net.minecraft.world.item.Item remainder = modern.getCraftingRemainingItem();
        if (remainder == null || remainder == Items.AIR) return null;
        return legacyItemOf(new net.minecraft.world.item.ItemStack(remainder));
    }

    public static void initVanilla(Item item, VanillaInfo info) {
        net.minecraft.world.item.Item modern = fixedModern(info, 0);
        if (modern == null) modern = vanillaItem(info.legacyName(), 0);
        boolean subtypes = info.modern() instanceof net.minecraft.world.item.Item[] split && split.length > 1;
        if (info.modern() == null && info.legacyId() >= 0) {
            net.minecraft.world.item.Item first = vanillaItem(info.legacyName(), 0);
            for (int meta = 1; meta < 16 && !subtypes; meta++) {
                net.minecraft.world.item.Item other = vanillaItem(info.legacyName(), meta);
                subtypes = other != Items.AIR && other != first;
            }
        }
        var stack = new net.minecraft.world.item.ItemStack(modern);
        item.mcc$setVanillaProperties(stack.getMaxStackSize(), stack.getMaxDamage(), subtypes);
    }

    private static void ensureVanilla() {
        if (vanillaReady) return;
        try {
            Class.forName("legacyconnector.v1_7_10.net.minecraft.init.Items", true, ItemBridge.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
        // Class.forName cost half of the render thread's time with a minimap mod reading every block of every section (Crafting Dead, #188).
        // Ready once the generated class's last constant is assigned (a call during its own static initializer returns early, before that).
        try {
            var c = Class.forName("legacyconnector.v1_7_10.net.minecraft.init.Items", false, ItemBridge.class.getClassLoader());
            var fields = c.getDeclaredFields();
            if (fields.length > 0 && fields[fields.length - 1].get(null) != null) vanillaReady = true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            // stays on the slow path
        }
    }

    private static volatile boolean vanillaReady;

    // ------------------------------------------------------------------ mod registration

    /**
     * A legacy item standing for a modern item a bridge created natively (a Forestry backpack made by Forestry itself): its stacks are
     * that modern item's, and a later registerItem of it only adds the mod's name for it.
     */
    public static synchronized Item wrapModern(String legacyName, net.minecraft.world.item.Item modern) {
        Item item = new Item(new VanillaInfo(legacyName, -1, modern));
        initVanilla(item, item.mcc$vanilla);
        index(legacyName, nextId++, item);
        return item;
    }

    /**
     * Makes {@code item} the item of {@code block} ({@code Item.getItemFromBlock}, so {@code new ItemStack(block, 1, meta)}): for a block object a bridge
     * hands out in place of a legacy library's block, whose stacks are modern items of another mod ({@link #wrapModernSubtypes}).
     */
    public static synchronized void aliasBlockItem(Block block, Item item) {
        BLOCK_ITEMS.put(block, item);
        cacheGeneration++;
    }

    /** Modern items of subtype wrappers ({@link #wrapModernSubtypes}) to their wrapper and legacy meta. */
    private static final Map<net.minecraft.world.item.Item, Object[]> SUBTYPE_REVERSE = new IdentityHashMap<>();

    /**
     * A legacy item with subtypes standing for several modern items, one per legacy meta ({@code modernByMeta[meta]}, null entries
     * and out-of-range metas fall back to meta 0): a bridge's replacement for a legacy library's metadata item (Forestry 4's
     * {@code craftingMaterial} is Forestry CE's pulsating mesh, silk wisp, woven silk, ...). Modern stacks read back as the wrapper
     * with their meta.
     */
    public static synchronized Item wrapModernSubtypes(String legacyName, net.minecraft.world.item.Item[] modernByMeta) {
        if (java.util.Arrays.stream(modernByMeta).allMatch(java.util.Objects::isNull)) throw new IllegalArgumentException("no modern item: " + legacyName);
        Item item = new Item(new VanillaInfo(legacyName, -1, modernByMeta.clone()));
        initVanilla(item, item.mcc$vanilla);
        index(legacyName, nextId++, item);
        for (int meta = 0; meta < modernByMeta.length; meta++) {
            if (modernByMeta[meta] != null) SUBTYPE_REVERSE.putIfAbsent(modernByMeta[meta], new Object[] {item, meta});
        }
        LEGACY_OF_MODERN.clear();
        cacheGeneration++;
        return item;
    }

    /** The modern item a wrapper stands for at {@code meta}, or null when it has none fixed (vanilla flattening decides). */
    private static net.minecraft.world.item.Item fixedModern(VanillaInfo info, int meta) {
        if (info.modern() instanceof net.minecraft.world.item.Item m) return m;
        if (info.modern() instanceof net.minecraft.world.item.Item[] split) {
            if (meta >= 0 && meta < split.length && split[meta] != null) return split[meta];
            for (net.minecraft.world.item.Item m : split) if (m != null) return m;
        }
        return null;
    }

    public static void register(Item item, String name, String modId) {
        // Forge ignores the id: the name is the active mod's (GTNHCoreMod registers GTNHBioItems with BartWorks' id and looks it up under its own)
        if (LegacyModContainer1710.active() != null) modId = null;
        registerLocked(item, name, modId);
    }

    private static synchronized void registerLocked(Item item, String name, String modId) {
        if (item.mcc$vanilla != null && item.mcc$vanilla.modern() != null && NAMES.containsKey(item)) {
            // a bridge's wrapper of a native modern item: only the mod's own name is new
            LegacyModContainer1710 active = LegacyModContainer1710.active();
            String domain = modId != null ? modId : active != null ? active.getModId() : "minecraft";
            BY_NAME.putIfAbsent(domain + ":" + name, item);
            return;
        }
        if (NAMES.containsKey(item)) {
            LOG.warn("Legacy item {} registered twice (as {})", item, name);
            return;
        }
        LegacyModContainer1710 owner = LegacyModContainer1710.active();
        // see BlockBridge.register: items an Immibis mod hands to Immibis Core are registered while no mod is active
        dev.modding.legacyconnector.core.LegacyModRecord byPackage = owner == null && modId == null ? BlockBridge.ownerByPackage(item.getClass()) : null;
        String domain = modId != null ? modId : owner != null ? owner.getModId() : byPackage != null ? byPackage.legacyId : "minecraft";
        // a mod passing its own id gets its own namespace too (a copy next to another version's copy has its own, LegacyModRecord.modernId)
        String namespace = owner != null && (modId == null || modId.equalsIgnoreCase(owner.record().legacyId)) ? owner.record().modernId
                : byPackage != null ? byPackage.modernId : Ids.modernModId(domain);
        ResourceLocation derivedBase = new ResourceLocation(namespace, Ids.normalizePath(name).replace('/', '_'));
        String legacyName = domain + ":" + name;
        // An ItemBlock registered under its block's name is that block's item (FML linked them by name): AE2 builds
        // its item blocks itself and registers them with registerItem.
        if (item instanceof ItemBlock ib && ib.mcc$block() != null && ib.mcc$block().mcc$modern != null
                && !BLOCK_ITEMS.containsKey(ib.mcc$block()) && legacyName.equalsIgnoreCase(String.valueOf(BlockBridge.nameOf(ib.mcc$block())))) {
            ResourceLocation blockId = BuiltInRegistries.BLOCK.getKey((net.minecraft.world.level.block.Block) ib.mcc$block().mcc$modern);
            registerBlockItem(ib, ib.mcc$block(), blockId, legacyName);
            return;
        }
        // a mapping list, or for a numbered id the item's own name, gives an unreadable name a readable one (blocks.names,
        // core/NameMappings); the derived ids stay aliases. After the item block case: that one takes its block's id.
        ResourceLocation base = dev.modding.legacyconnector.core.NameMappings.mappedOrOwnName(dev.modding.legacyconnector.core.NameMappings.Kind.BLOCK_ITEM,
                derivedBase, domain, () -> BlockBridge.ownName(item.getUnlocalizedName()), BlockBridge::idTaken, derivedBase.getPath(), name);
        index(legacyName, nextId++, item);
        MOD_ITEMS.add(item);
        if (VanillaEquivalents.considerItem(item, name)) {
            // its stacks are the vanilla item from now on, and that vanilla item reads back as this item: drop cached answers
            LEGACY_OF_MODERN.clear();
            cacheGeneration++;
        }
        for (int meta : discoverMetas(item)) {
            LegacyItemAdapter adapter = new LegacyItemAdapter(item, meta, properties(item));
            item.mcc$variants.put(meta, LegacyRegistrar.register(BuiltInRegistries.ITEM, variantId(item, base, meta), adapter));
            BlockBridge.aliasRenamed(BuiltInRegistries.ITEM, derivedVariant(derivedBase, meta), variantId(item, base, meta));
        }
        Runnable growItem = () -> {
            Item runs = RUNS_AS.getOrDefault(item, item); // after a swap (adoptModItem) new variants run the replacement
            for (int meta : discoverMetas(runs)) {
                if (item.mcc$variants.containsKey(meta)) continue;
                LegacyItemAdapter adapter = new LegacyItemAdapter(runs, meta, properties(runs));
                item.mcc$variants.put(meta, LegacyRegistrar.register(BuiltInRegistries.ITEM, variantId(item, base, meta), adapter));
                if (runs != item) runs.mcc$variants.put(meta, item.mcc$variants.get(meta));
                BlockBridge.aliasRenamed(BuiltInRegistries.ITEM, derivedVariant(derivedBase, meta), variantId(item, base, meta));
            }
        };
        GROWERS.put(item, growItem);
        if (discoveryFailed) {
            discoveryFailed = false;
            retryLater(growItem);
        }
        if (listsLate(item)) lateGrow(growItem);
    }

    /**
     * Items a numeric-id mod (1.4.7 to 1.6.4) constructed with {@code new Item(id)} and never passed to a registry: before 1.7 nothing
     * required it (the constructor put the item in {@code Item.itemsList}; More Swords never registers its swords). They are registered under
     * their unlocalized name for the mod whose phase constructed them (see {@link BlockBridge#implicitOwner}).
     */
    public static synchronized int registerImplicit() {
        return 0;
    }

    private static int registerImplicitInSpace() {
        return 0;
    }

    /** Items whose getSubItems failed while mods were still registering (it may need content created later). */
    private static final List<Runnable> RETRY = new ArrayList<>();
    /** The mod that registered each {@link #RETRY} entry (modern id), so its subtypes are listed after its own init. */
    private static final List<String> RETRY_OWNER = new ArrayList<>();

    /**
     * An item whose own class lists its subtypes through the Forge item hook {@code addCreativeItems} from state that other code fills later (RedPower's ItemMicro asks its
     * placers, which the Wiring, Machine and Control mods register in their own init, after the micro block item exists): its subtypes are listed once more when every mod has
     * loaded. Only ever adds variants.
     */
    private static boolean listsLate(Item item) {
        try {
            if (!item.getHasSubtypes()) return false;
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
        for (Class<?> c = item.getClass(); c != null && c != Object.class && !c.getName().startsWith("legacyconnector."); c = c.getSuperclass()) {
            try {
                for (java.lang.reflect.Method m : c.getDeclaredMethods()) if (m.getName().equals("addCreativeItems")) return true;
            } catch (LinkageError e) {
                // a method signature names a class of an optional API that is not installed (Applied Energistics 1.5.2: Universal Electricity)
                return false;
            }
        }
        return false;
    }

    private static void lateGrow(Runnable r) {
        RETRY.add(r);
        RETRY_OWNER.add("\u0000late");
    }

    private static void retryLater(Runnable r) {
        var c = dev.modding.legacyconnector.v1_7_10.LegacyModContainer1710.active();
        RETRY.add(r);
        RETRY_OWNER.add(c == null ? null : c.record().modernId);
    }
    private static boolean discoveryFailed;
    private static boolean deferring;
    private static boolean retrying;
    /** Set while a subtype listing skipped a block of a mod whose init has not run yet: the listing is asked again later. */
    private static boolean discoveryPartial;
    /** Mods (modern ids) whose init has run, and whether every legacy mod has finished postInit. */
    private static final java.util.Set<String> INIT_DONE = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static volatile boolean allInitDone;
    private static final Map<Class<?>, java.util.Optional<dev.modding.legacyconnector.core.LegacyModRecord>> OWNERS = new java.util.concurrent.ConcurrentHashMap<>();

    public static void markInitDone(String modernId) {
        INIT_DONE.add(modernId);
    }

    public static void markAllInitDone() {
        allInitDone = true;
    }

    /**
     * A block listed while ANOTHER item's subtypes are being discovered (Thermal Dynamics' covers list every block's subtypes): in 1.7.10 that
     * listing ran when the creative tabs were filled, after every mod's init; here it runs at the end of the listing mod's init. A block of a
     * mod whose init has not run yet is skipped, since its getSubBlocks would initialize that mod's classes out of their order (ChromatiCraft's
     * progression classes failed for the whole session), and the listing is asked again once every mod has loaded. A foreign block whose
     * listing reads its icons gets them registered first; one that still fails is left out of the listing instead of ending it.
     *
     * @return false when this is not such a listing (the caller lists the block itself)
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static boolean listForeignSubBlocks(ItemBlock ib, Block block, Item item, legacyconnector.v1_7_10.net.minecraft.creativetab.CreativeTabs tab, List list) {
        Item listing = discovering;
        if (listing == null || listing == ib || block == null) return false;
        if (!allInitDone) {
            var owner = ownerOf(block.getClass());
            if (owner != null && !INIT_DONE.contains(owner.modernId) && owner != ownerOf(listing.getClass())) {
                discoveryPartial = true;
                return true;
            }
        }
        int size = list.size();
        try {
            block.getSubBlocks(item, tab, list);
        } catch (RuntimeException | LinkageError first) {
            while (list.size() > size) list.remove(list.size() - 1);
            if (first instanceof LinkageError) return true;
            registerIconsForDiscovery(ib);
            try {
                block.getSubBlocks(item, tab, list);
            } catch (RuntimeException | LinkageError e) {
                while (list.size() > size) list.remove(list.size() - 1);
                LOG.debug("{} left out of the subtype listing of {}: {}", block, listing, e.toString());
            }
        }
        return true;
    }

    /** The legacy mod a class belongs to: the one whose main class shares at least its first two package segments. */
    private static dev.modding.legacyconnector.core.LegacyModRecord ownerOf(Class<?> type) {
        return OWNERS.computeIfAbsent(type, k -> {
            var o = BlockBridge.ownerOf(k);
            if (o == null || o.mainClassName == null) return java.util.Optional.empty();
            String[] a = o.mainClassName.split("\\."), b = k.getName().split("\\.");
            return a.length > 2 && b.length > 2 && a[0].equals(b[0]) && a[1].equals(b[1]) ? java.util.Optional.of(o) : java.util.Optional.empty();
        }).orElse(null);
    }

    /** While set, subtype discovery waits for {@link #retryFailedDiscovery()} (the end of the registering mod's init). */
    public static synchronized void setDeferDiscovery(boolean on) {
        deferring = on;
    }

    /** Called once every legacy mod has loaded: subtypes that could not be listed during registration. */
    public static synchronized void retryFailedDiscovery() {
        retryFailedDiscovery(null);
        findDroppedSubtypes();
        learnSubtypeNames();
    }

    /**
     * Asks every subtype that was registered under a number ({@code <base>_<meta>}, its mod could not name it while loading) for its name
     * now, and keeps the names it gives (core/LearnedNames): from the next start on it is registered under that name, the number an alias.
     * Run once every mod has loaded and again when a world starts (the client's languages are loaded by then). English only.
     */
    public static synchronized void learnSubtypeNames() {
        if (!"en_us".equals(net.minecraft.locale.Language.getInstance().getOrDefault("language.code", "en_us"))) return;
        int learned = 0;
        for (Item item : new ArrayList<>(MOD_ITEMS)) {
            if (item.mcc$variants.size() < 2) continue;
            net.minecraft.world.item.Item first = item.mcc$variants.get(0);
            ResourceLocation base = first == null ? null : BuiltInRegistries.ITEM.getKey(first);
            if (base == null) continue;
            String baseName = null;
            boolean asked = false;
            for (var e : item.mcc$variants.entrySet()) {
                int meta = e.getKey();
                if (meta == 0) continue;
                ResourceLocation id = BuiltInRegistries.ITEM.getKey(e.getValue());
                if (id == null || !id.getPath().equals(base.getPath() + "_" + meta)) continue; // named already
                String derived = dev.modding.legacyconnector.core.NameMappings.derived(
                        dev.modding.legacyconnector.core.NameMappings.Kind.BLOCK_ITEM, base).getPath() + "_" + meta;
                if (dev.modding.legacyconnector.core.LearnedNames.get(base.getNamespace(), derived) != null) continue;
                if (!asked) {
                    baseName = learnableName(item, 0);
                    asked = true;
                }
                String name = learnableName(item, meta);
                if (name == null || name.equals(baseName) || name.equals(base.getPath())) continue;
                for (String c : new String[] {name, base.getPath() + "_" + name}) {
                    if (c.length() > 96 || BlockBridge.idTaken(new ResourceLocation(base.getNamespace(), c))
                            || dev.modding.legacyconnector.core.LearnedNames.used(base.getNamespace(), c)) continue;
                    if (dev.modding.legacyconnector.core.LearnedNames.learn(base.getNamespace(), derived, c)) learned++;
                    break;
                }
            }
        }
        dev.modding.legacyconnector.core.LearnedNames.save();
        if (learned > 0) LOG.info("Learned the names of {} numbered item subtype(s); they are registered under them from the next start on (config/legacyconnector/learned-names.txt)", learned);
    }

    /** The id path a subtype's own name gives (English name, else display name, else name key), or null. */
    private static String learnableName(Item item, int meta) {
        Item outer = discovering;
        discovering = item;
        try {
            String own = dev.modding.legacyconnector.core.NameMappings.steady(() -> BlockBridge.subtypeOwnName(item, meta));
            return own == null ? null : dev.modding.legacyconnector.core.NameMappings.ownPath(own.replaceFirst("^(item|tile)\\.", ""));
        } catch (RuntimeException | LinkageError e) {
            return null;
        } finally {
            discovering = outer;
        }
    }

    /** The metas each item's getSubItems listed while it was registered (not the unlisted ones the layer found itself). */
    private static final Map<Item, TreeSet<Integer>> LISTED_AT_REGISTRATION = new java.util.IdentityHashMap<>();
    /** Each subtype item's variant registration, run again for subtypes it lists only once every mod has loaded. */
    private static final Map<Item, Runnable> GROWERS = new java.util.IdentityHashMap<>();
    /** Variants of subtypes their item listed at registration and no longer lists once every mod has loaded. */
    private static final List<net.minecraft.world.item.Item> DROPPED_VARIANTS = new ArrayList<>();

    /**
     * 1.7.10 asked for subtypes only when the creative tabs were filled, after every mod's init; the layer asks at registration to make
     * one modern item per subtype. An item whose list shrinks in between (init replaces its tables: a book item registered with four
     * books and then given one) keeps variants the mod no longer handles, whose name, icon and tooltip index past its tables. Those (not
     * listed any more, and their name throws; never metadata 0) stay registered, since worlds may hold them, but are hidden from the
     * recipe viewers, as they were absent from 1.7.10's item lists. A subtype that is only listed differently keeps its place.
     */
    private static void findDroppedSubtypes() {
        int hidden = 0;
        int grownItems = 0;
        int before = BuiltInRegistries.ITEM.size();
        for (var e : LISTED_AT_REGISTRATION.entrySet()) {
            Item item = e.getKey();
            java.util.Set<Integer> now = listedNow(item);
            if (now == null || now.isEmpty()) continue; // a list that fails or is empty now proves nothing
            // subtypes added after the item's mod finished init (another mod's IMC or postInit: materials sent to Tinkers' Construct make
            // part subtypes of its part items) get their own variants, as 1.7.10 listed them when the creative tabs were filled
            boolean grows = false;
            for (int meta : now) grows |= !item.mcc$variants.containsKey(meta);
            Runnable grower = grows ? GROWERS.get(item) : null;
            if (grower != null) {
                try {
                    grower.run();
                    grownItems++;
                } catch (RuntimeException | LinkageError ex) {
                    LOG.warn("Late subtypes of {} could not be registered", item, ex);
                }
            }
            for (int meta : e.getValue()) {
                // an item lists differently after init for many reasons (charged tools listed charged only, ores listed by config):
                // only a subtype the item can no longer even name is one it stopped handling
                if (now.contains(meta) || meta == 0 || namesSubtype(item, meta)) continue;
                net.minecraft.world.item.Item variant = item.mcc$variants.get(meta);
                if (variant != null && !DROPPED_VARIANTS.contains(variant)) {
                    DROPPED_VARIANTS.add(variant);
                    hidden++;
                }
            }
        }
        LISTED_AT_REGISTRATION.clear();
        GROWERS.clear();
        if (grownItems > 0) LOG.info("{} item(s) listed subtypes added after their mod's init: {} more item variant(s)", grownItems, BuiltInRegistries.ITEM.size() - before);
        if (hidden > 0) {
            List<String> ids = new ArrayList<>();
            for (var v : DROPPED_VARIANTS) ids.add(String.valueOf(BuiltInRegistries.ITEM.getKey(v)));
            LOG.info("{} subtype variant(s) are no longer listed by their items after init; hidden from the recipe viewers: {}", hidden, ids);
        }
    }

    /** Whether the item still names the subtype (its name lookups do not throw). */
    private static boolean namesSubtype(Item item, int meta) {
        Item outer = discovering;
        discovering = item;
        try {
            ItemStack stack = new ItemStack(item, 1, meta);
            item.getUnlocalizedName(stack); // (not the display name: some read the client player, absent at init)
            return true;
        } catch (RuntimeException | LinkageError e) {
            return false;
        } finally {
            discovering = outer;
        }
    }

    /** The metas the item lists now, or null when listing fails. */
    private static java.util.Set<Integer> listedNow(Item item) {
        Item outer = discovering;
        discovering = item;
        try {
            List<Object> list = new ArrayList<>();
            item.getSubItems(item, item.getCreativeTab(), list);
            java.util.Set<Integer> out = new java.util.HashSet<>();
            for (Object o : list) if (o instanceof ItemStack s && s.getItem() == item) out.add(s.getItemDamage() & 0x7FFF);
            return out;
        } catch (RuntimeException | LinkageError e) {
            return null;
        } finally {
            discovering = outer;
        }
    }

    /** Stacks of the variants {@link #findDroppedSubtypes} hid, for the recipe viewers. */
    public static synchronized List<net.minecraft.world.item.ItemStack> droppedVariantStacks() {
        List<net.minecraft.world.item.ItemStack> out = new ArrayList<>();
        for (var v : DROPPED_VARIANTS) out.add(new net.minecraft.world.item.ItemStack(v));
        return out;
    }

    /** The entries registered by one mod (its modern id), or all of them for null. */
    public static synchronized void retryFailedDiscovery(String owner) {
        List<Runnable> todo = new ArrayList<>();
        for (int i = 0; i < RETRY.size(); i++) {
            if (owner == null || owner.equals(RETRY_OWNER.get(i))) {
                todo.add(RETRY.remove(i));
                RETRY_OWNER.remove(i);
                i--;
            }
        }
        int before = BuiltInRegistries.ITEM.size();
        retrying = true;
        try {
            for (int i = 0; i < todo.size(); i++) {
                Runnable r = todo.get(i);
                discoveryFailed = false;
                try {
                    r.run();
                } catch (RuntimeException | LinkageError e) {
                    LOG.warn("Subtype discovery failed again", e);
                }
                // still incomplete at the end of its mod's init (content its postInit creates, a block of a mod not yet initialized):
                // asked once more when every mod has loaded
                if (discoveryFailed && owner != null) {
                    RETRY.add(r);
                    RETRY_OWNER.add(null);
                }
                discoveryFailed = false;
            }
        } finally {
            retrying = false;
        }
        if (!todo.isEmpty()) LOG.debug("Late subtype discovery: {} item(s), {} more item variant(s)", todo.size(), BuiltInRegistries.ITEM.size() - before);
    }

    public static synchronized void registerBlockItem(ItemBlock item, Block block, ResourceLocation requestedId, String legacyName) {
        ResourceLocation blockId = requestedId;
        if (blockId == null || blockId.equals(BuiltInRegistries.BLOCK.getDefaultKey())) {
            // the block's modern twin is not in the block registry (getKey answers the default, air): every such item would
            // register as minecraft:air and be dropped as a duplicate. Use the legacy name the item is registered by.
            blockId = Ids.location(legacyName, "minecraft");
            LOG.warn("Block item {} ({}) of block {} has no registered modern block; registering it as {}", legacyName, item.getClass().getName(),
                    block == null ? null : block.getClass().getName(), blockId);
        }
        final ResourceLocation id = blockId;
        index(legacyName, nextId++, item);
        MOD_ITEMS.add(item);
        BLOCK_ITEMS.put(block, item);
        ITEM_BLOCKS.put(item, block);
        LegacyBlockAdapter adapter = block == null ? null : (LegacyBlockAdapter) block.mcc$modern;
        if (adapter == null) {
            // no modern block: a BlockItem without a block breaks every mod that walks the item registry (Supplementaries'
            // fire behaviours called getBlock().defaultBlockState() and no world could load). The legacy item stays known to legacy code.
            LOG.warn("Block item {} is not registered as a modern item: its block {} has no modern block", legacyName,
                    block == null ? null : block.getClass().getName());
            return;
        }
        List<Integer> metas = new ArrayList<>(discoverMetas(item));
        Collections.reverse(metas); // meta 0 last, so it becomes the block's canonical BlockItem
        for (int meta : metas) {
            LegacyBlockItemAdapter modern = new LegacyBlockItemAdapter(adapter, item, meta, properties(item));
            item.mcc$variants.put(meta, LegacyRegistrar.register(BuiltInRegistries.ITEM, variantId(item, id, meta), modern));
            BlockBridge.aliasRenamed(BuiltInRegistries.ITEM, derivedVariant(dev.modding.legacyconnector.core.NameMappings.derived(
                    dev.modding.legacyconnector.core.NameMappings.Kind.BLOCK_ITEM, id), meta), variantId(item, id, meta));
        }
        Runnable growBlockItem = () -> {
            for (int meta : discoverMetas(item)) {
                if (item.mcc$variants.containsKey(meta)) continue;
                LegacyBlockItemAdapter modern = new LegacyBlockItemAdapter(adapter, item, meta, properties(item));
                item.mcc$variants.put(meta, LegacyRegistrar.register(BuiltInRegistries.ITEM, variantId(item, id, meta), modern));
                BlockBridge.aliasRenamed(BuiltInRegistries.ITEM, derivedVariant(dev.modding.legacyconnector.core.NameMappings.derived(
                        dev.modding.legacyconnector.core.NameMappings.Kind.BLOCK_ITEM, id), meta), variantId(item, id, meta));
            }
        };
        if (discoveryFailed) {
            discoveryFailed = false;
            retryLater(growBlockItem);
        }
        GROWERS.put(item, growBlockItem);
        if (listsLate(item)) lateGrow(growBlockItem);
    }

    /** The id of an item's damage variant: its own name (English name, else name key; core/NameMappings), {@code <base>_<meta>} only without one. */
    private static ResourceLocation variantId(Item item, ResourceLocation base, int meta) {
        // a subtype of numbered content takes the English name of that damage value (core/NameMappings)
        return dev.modding.legacyconnector.core.NameMappings.subtype(dev.modding.legacyconnector.core.NameMappings.Kind.BLOCK_ITEM, base, meta, null,
                () -> BlockBridge.subtypeOwnName(item, meta),
                () -> BlockBridge.subtypeKey(item, meta), BlockBridge::idTaken);
    }

    /** The id the layer gave an item's damage variant before any mapping ({@code <derived base>_<meta>}): an alias of the mapped one. */
    private static ResourceLocation derivedVariant(ResourceLocation derivedBase, int meta) {
        return meta == 0 ? derivedBase : new ResourceLocation(derivedBase.getNamespace(), derivedBase.getPath() + "_" + meta);
    }

    /**
     * The attack damage the legacy item declares through {@code getAttributeModifiers}/{@code getItemAttributeModifiers} (mods override
     * them to give their tools and weapons damage); falls back to the item's own damage field.
     */
    @SuppressWarnings("rawtypes")
    private static float attackDamageFromModifiers(Item item, net.minecraft.world.item.ItemStack stack, float fallback) {
        try {
            com.google.common.collect.Multimap map = item.getAttributeModifiers(ItemStack.mcc$wrap(stack));
            if (map == null) return fallback;
            String key = legacyconnector.v1_7_10.net.minecraft.entity.SharedMonsterAttributes.attackDamage.getAttributeUnlocalizedName();
            java.util.Collection values = map.get(key);
            if (values == null || values.isEmpty()) return fallback;
            double sum = 0;
            for (Object o : values) {
                if (o instanceof legacyconnector.v1_7_10.net.minecraft.entity.ai.attributes.AttributeModifier m && m.getOperation() == 0) sum += m.getAmount();
            }
            return sum > 0 ? (float) sum : fallback;
        } catch (RuntimeException | LinkageError e) {
            return fallback;
        }
    }

    /**
     * The 1.21 attack speed of a legacy weapon (attacks per second), or NaN for none: 1.7.10 had no cooldown, so a legacy sword or tool given
     * only damage swung at the bare hand's 4.0 and the cooldown never applied. As 1.9 fitted vanilla's: swords 1.6, pickaxes 1.2, shovels and
     * axes 1.0 (and their subclasses: every mod's weapons built on them). Off with {@code items.modernCombat=false}.
     */
    public static double legacyAttackSpeed(Item item) {
        return legacyAttackSpeed(item, dev.modding.legacyconnector.core.LegacyConfig.modernWeaponCombat());
    }

    static double registeredAttackSpeed(Item item, boolean modern, boolean legacyAttacks) {
        return switch (LegacyCombat1710.mode(modern, legacyAttacks)) {
            case MODERN_TABLE -> legacyAttackSpeed(item, true);
            case NO_COOLDOWN -> LegacyCombat1710.NO_COOLDOWN_SPEED;
            case BARE_HAND -> Double.NaN;
        };
    }

    private static double legacyAttackSpeed(Item item, boolean modern) {
        if (!modern) return Double.NaN;
        if (item instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemSword) return 1.6D;
        if (item instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemPickaxe) return 1.2D;
        if (item instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemSpade || item instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemAxe) return 1.0D;
        // other tools (hammers, multi-tools, mattocks) swing like the pickaxe; any other item with attack damage (mods' weapons that do not extend
        // ItemSword: daggers, scythes, battleaxes) like a sword. Asked only for items that deal damage.
        if (item instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemTool) return 1.2D;
        return 1.6D;
    }

    /** Whether the stack carries the no-cooldown attack speed of {@link #registeredAttackSpeed} (its tooltip line is noise). */
    public static boolean hasNoCooldownSpeed(net.minecraft.world.item.ItemStack stack) {
        for (var entry : stack.getAttributeModifiers(net.minecraft.world.entity.EquipmentSlot.MAINHAND)
                .get(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED)) {
            if (entry.getAmount() == LegacyCombat1710.NO_COOLDOWN_SPEED - 4.0D) return true;
        }
        return false;
    }

    /** Drops the attack speed line of legacy weapons that have no cooldown (the number would only say 1024). */
    public static void hideNoCooldownLine(net.minecraftforge.event.entity.player.ItemTooltipEvent e) {
        if (!hasNoCooldownSpeed(e.getItemStack())) return;
        e.getToolTip().removeIf(LegacyCombat1710::isAttackSpeedLine);
    }

    private static final java.util.UUID[] LEGACY_ARMOR_UUIDS = {
            java.util.UUID.fromString("845DB27C-C624-495F-8C9F-6020A9A58B6B"),
            java.util.UUID.fromString("D8499B04-0E66-4726-AB29-64469D734E0D"),
            java.util.UUID.fromString("9F3D476D-C118-4544-8365-64846904B48E"),
            java.util.UUID.fromString("2AD3F246-FEE1-4E67-B886-69FD380BB150")
    };
    private static final java.util.UUID BASE_ATTACK_DAMAGE_UUID = java.util.UUID.fromString("CB3F55D3-645C-4F38-A497-9C13A33DB5CF");
    private static final java.util.UUID BASE_ATTACK_SPEED_UUID = java.util.UUID.fromString("FA233E1C-4180-4865-B01B-BCCE9785ACA3");

    @SuppressWarnings("rawtypes")
    private static void addArmorAttributeModifiers(Item item, int armorType, net.minecraftforge.event.ItemAttributeModifierEvent event) {
        try {
            com.google.common.collect.Multimap map = item.getAttributeModifiers(ItemStack.mcc$wrap(event.getItemStack()));
            if (map == null || map.isEmpty()) return;
            var attributes = new java.util.LinkedHashMap<String, net.minecraft.world.entity.ai.attributes.Attribute>();
            attributes.put("generic.movementSpeed", net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            attributes.put("generic.maxHealth", net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
            attributes.put("generic.knockbackResistance", net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE);
            int n = 0;
            for (var entry : attributes.entrySet()) {
                java.util.Collection values = map.get(entry.getKey());
                if (values == null) continue;
                for (Object o : values) {
                    if (!(o instanceof legacyconnector.v1_7_10.net.minecraft.entity.ai.attributes.AttributeModifier m)) continue;
                    var op = switch (m.getOperation()) {
                        case 1 -> net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.MULTIPLY_BASE;
                        case 2 -> net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.MULTIPLY_TOTAL;
                        default -> net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADDITION;
                    };
                    java.util.UUID uuid = m.getID() != null ? m.getID()
                            : java.util.UUID.nameUUIDFromBytes(("legacy_armor_attr_" + armorType + "_" + n++).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    event.addModifier(entry.getValue(), new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                            uuid, "legacy_armor_attr_" + armorType + "_" + n, m.getAmount(), op));
                }
            }
        } catch (RuntimeException | LinkageError e) {
            // ignore
        }
    }

    public static boolean wornByDamage(Item item) {
        return item.isDamageable() || item.mcc$damageCounter;
    }

    private static boolean damageCounter(Item item, java.util.Set<Integer> metas) {
        int max;
        try {
            max = item.getMaxDamage();
            if (max <= 0 || !item.getHasSubtypes()) return false;
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
        for (int meta : metas) if (meta != 0 && meta != max) return false;
        for (Class<?> c = item.getClass(); c != null && c != Object.class && !c.getName().startsWith("legacyconnector."); c = c.getSuperclass()) {
            try {
                for (java.lang.reflect.Method m : c.getDeclaredMethods()) {
                    if (m.getParameterCount() == 1 && (m.getName().equals("showDurabilityBar") || m.getName().equals("getDurabilityForDisplay"))) return true;
                }
            } catch (LinkageError e) {
                return false;
            }
        }
        return false;
    }

    private static net.minecraft.world.item.Item.Properties properties(Item item) {
        var p = dev.modding.legacyconnector.core.host.HostProperties.item();
        if (wornByDamage(item)) p.durability(item.getMaxDamage());
        else p.stacksTo(Math.max(1, Math.min(64, item.getItemStackLimit())));
        if (item.hasContainerItem() && item.getContainerItem() != null && item.getContainerItem().mcc$variants.containsKey(0)) {
            p.craftRemainder(item.getContainerItem().mcc$variants.get(0));
        }
        return p;
    }

    /** Asks the legacy item which subtypes exist ({@code getSubItems}); always includes 0. */
    private static void registerIconsForDiscovery(Item item) {
        // the maps are thrown away: what the icons subscribe is replaced by the atlas's own (ReflectiveEventBus.IconPass)
        try (var pass = dev.modding.legacyconnector.core.event.ReflectiveEventBus.IconPass.detached()) {
            if (item instanceof ItemBlock ib && ib.mcc$block() != null) {
                ib.mcc$block().registerBlockIcons(new legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.TextureMap(0, "textures/blocks"));
            }
            int sprites = item.getSpriteNumber();
            item.registerIcons(new legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.TextureMap(sprites, sprites == 0 ? "textures/blocks" : "textures/items"));
        } catch (RuntimeException | LinkageError e) {
            LOG.debug("Icon registration for subtype discovery failed for {}", item, e);
        }
    }

    /** Whether a constructor of the item's own (mod) class is still running: the item registers itself before it is fully built. */
    private static boolean inOwnConstructor(Item item) {
        Class<?> type = item.getClass();
        try {
            return STACK.walk(frames -> frames.anyMatch(f -> f.getMethodName().equals("<init>") && f.getDeclaringClass() != Object.class
                    && !f.getDeclaringClass().getName().startsWith("legacyconnector.") && f.getDeclaringClass().isAssignableFrom(type)));
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    private static final StackWalker STACK = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);

    private static int distinctMetas(Item item, List<Object> list) {
        java.util.Set<Integer> out = new java.util.HashSet<>();
        for (Object o : list) if (o instanceof ItemStack s && s.getItem() == item) out.add(s.getItemDamage() & 0x7FFF);
        return out.size();
    }

    private static List<Integer> discoverMetas(Item item) {
        TreeSet<Integer> metas = new TreeSet<>();
        metas.add(0);
        // an item registered by its own constructor is asked again after its mod's init even when it has no subtypes yet: the rest of the
        // constructor may turn them on (Botania's ItemMod registers itself before setHasSubtypes(true): every ingot, petal and rune was one item)
        if (!retrying && (item.getHasSubtypes() && deferring || inOwnConstructor(item))) {
            // Forge asked for subtypes when the creative tabs were filled, long after the mod's content existed;
            // some mods' getSubItems read content their preInit has not created yet. An item registered by its own constructor
            // lists its subtypes from fields the rest of the constructor fills (Applied Energistics 1.4.7's materials: every
            // subtype was the first one, so the ingotQuartz tag held the Conversion Matrix, #359).
            discoveryFailed = true;
        } else if (item.getHasSubtypes()) {
            List<Object> list = new ArrayList<>();
            discovering = item;
            discoveryPartial = false;
            try {
                try {
                    item.getSubItems(item, item.getCreativeTab(), list);
                } catch (RuntimeException firstFailure) {
                    // Many getSubItems read arrays that registerIcons fills (icons.length), which only runs on the client in
                    // 1.7.10; run it against a detached register and ask again.
                    list.clear();
                    registerIconsForDiscovery(item);
                    item.getSubItems(item, item.getCreativeTab(), list);
                }
                if (distinctMetas(item, list) < 2) {
                    // No failure, but an item whose subtype list is built from arrays registerIcons fills (icons.length) answers with
                    // one stack, or none, until the icons exist: on the client those are registered before any creative tab is filled
                    // (Ars Magica 2's ore, essence and runes only got their first variant). Ask again with the icons registered.
                    List<Object> again = new ArrayList<>();
                    registerIconsForDiscovery(item);
                    try {
                        item.getSubItems(item, item.getCreativeTab(), again);
                        if (distinctMetas(item, again) > distinctMetas(item, list)) {
                            list.clear();
                            list.addAll(again);
                        }
                    } catch (RuntimeException ignored) {
                        // keep the first answer
                    }
                }
            } catch (RuntimeException | LinkageError e) {
                // asked again once the mod's init (and every mod) has run: many lists read tables init fills (machine side configs),
                // and 1.7.10 only listed subtypes for the creative tabs, long after that. Only the last attempt is worth a warning.
                if (retrying) LOG.warn("getSubItems failed for {} while discovering subtypes; registering metadata 0 only", item, e);
                else LOG.debug("getSubItems failed for {} during registration; asked again after init", item, e);
                discoveryFailed = true;
            } finally {
                discovering = null;
            }
            if (discoveryPartial) {
                discoveryPartial = false;
                discoveryFailed = true;
            }
            for (Object o : list) if (o instanceof ItemStack s && s.getItem() == item) metas.add(s.getItemDamage() & 0x7FFF);
            if (damageCounter(item, metas)) {
                // its damage counts something (spent ammunition, used charge), not variants: one modern item with durability
                if (!item.mcc$damageCounter) LOG.info("{} ({}) counts its damage as wear (max {}, listed {}): one item with durability, not a subtype per value", item.getClass().getName(), item.getUnlocalizedName(), item.getMaxDamage(), metas);
                item.mcc$damageCounter = true;
                return new ArrayList<>(List.of(0));
            }
            if (!list.isEmpty()) LISTED_AT_REGISTRATION.computeIfAbsent(item, k -> new TreeSet<>()).addAll(metas);
            addUnlistedSubtypes(item, metas);
            if (metas.size() > 512) {
                LOG.warn("{} reports {} subtypes; flattening only the first 512", item, metas.size());
                while (metas.size() > 512) metas.pollLast();
            }
        }
        return new ArrayList<>(metas);
    }

    /**
     * Subtypes a mod keeps out of its creative tab but makes in play: Witchery's bound waystone (meta 13, made by a ritual),
     * rowan berries and artichoke are hidden {@code ItemGeneral} subtypes. Without a variant of their own their stacks are the
     * item's first variant and show its icon (the candelabra). A gap between listed metas is a subtype when the item names it
     * differently from every listed one; probed only for items whose listing is nearly dense (few gaps), so items that name
     * any damage value ("item.x.37") do not grow hundreds of variants.
     */
    private static void addUnlistedSubtypes(Item item, TreeSet<Integer> metas) {
        if (metas.size() < 2) return;
        int max = metas.last();
        int gaps = max + 1 - metas.size();
        if (max > 1024 || gaps == 0 || gaps > metas.size()) return;
        java.util.Set<String> names = new java.util.HashSet<>();
        Item outer = discovering;
        discovering = item;
        try {
            for (int m : metas) {
                String n = subtypeName(item, m);
                if (n != null) names.add(n);
            }
        } finally {
            discovering = outer;
        }
        if (names.size() < metas.size() / 2) return; // listed subtypes do not have names of their own
        try {
            String base = item.getUnlocalizedName();
            if (base != null) names.add(base);
        } catch (RuntimeException | LinkageError ignored) {
        }
        discovering = item;
        try {
            for (int m = 1; m < max; m++) {
                if (metas.contains(m)) continue;
                String n = subtypeName(item, m);
                if (n != null && names.add(n)) metas.add(m);
            }
        } finally {
            discovering = outer;
        }
    }

    private static String subtypeName(Item item, int meta) {
        try {
            return item.getUnlocalizedName(new ItemStack(item, 1, meta));
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ legacy <-> modern stacks

    private static net.minecraft.world.item.ItemStack transmuteCopy(net.minecraft.world.item.ItemStack stack, net.minecraft.world.item.Item nextItem, int count) {
        net.minecraft.world.item.ItemStack moved = new net.minecraft.world.item.ItemStack(nextItem, count);
        if (stack.hasTag()) moved.setTag(stack.getTag().copy());
        return moved;
    }

    public static net.minecraft.world.item.ItemStack toModern(Item item, int count, int meta) {
        if (item == null) return net.minecraft.world.item.ItemStack.EMPTY;
        if (item == discovering) {
            var probe = new net.minecraft.world.item.ItemStack(Items.BARRIER, Math.max(count, 1));
            CompatComponents.setLegacyMeta(probe, meta);
            return probe;
        }
        if (item.mcc$vanilla != null) {
            VanillaInfo info = item.mcc$vanilla;
            if (SPAWN_EGG.equals(info.legacyName()) && meta != Short.MAX_VALUE) {
                net.minecraft.world.item.SpawnEggItem egg = SpawnEggIds.eggOf(meta);
                if (egg != null) return new net.minecraft.world.item.ItemStack(egg, count);
                var inert = new net.minecraft.world.item.ItemStack(Items.BARRIER, Math.max(count, 1));
                CompatComponents.setLegacyMeta(inert, meta);
                return inert;
            }
            net.minecraft.world.item.Item fixed = fixedModern(info, meta);
            net.minecraft.world.item.Item modern = fixed != null ? fixed : vanillaItem(info.legacyName(), item.getHasSubtypes() ? meta : 0);
            // Some 1.7 ItemBlocks (lit_furnace, double slabs) survived flattening only as block states.
            if (modern == Items.AIR && item instanceof ItemBlock ib && ib.mcc$block() != null) {
                modern = BlockBridge.toModern(ib.mcc$block(), meta).getBlock().asItem();
            }
            var stack = new net.minecraft.world.item.ItemStack(modern, count);
            if (modern instanceof net.minecraft.world.item.MapItem) {
                if (meta == Short.MAX_VALUE) CompatComponents.setLegacyMeta(stack, meta);
                else if (meta >= 0) stack.getOrCreateTag().putInt("map", meta);
                return stack;
            }
            if (meta == Short.MAX_VALUE) {
                if (!stack.isEmpty()) CompatComponents.setLegacyMeta(stack, meta);
            } else if (stack.isDamageableItem() && meta > 0) {
                stack.setDamageValue(meta);
            } else if (!stack.isDamageableItem() && meta > 0) {
                Object[] reverse = vanillaReverse(modern);
                if (reverse == null || !Integer.valueOf(meta).equals(reverse[1])) CompatComponents.setLegacyMeta(stack, meta);
            }
            return stack;
        }
        if (item instanceof ItemBlock ib && ib.mcc$block() != null) {
            var vanillaItem = VanillaEquivalents.item(ib.mcc$block(), meta);
            if (vanillaItem != null) return new net.minecraft.world.item.ItemStack(vanillaItem, count);
        }
        var equivalent = VanillaEquivalents.item(item);
        if (equivalent != null) return new net.minecraft.world.item.ItemStack(equivalent, count);
        if (item.mcc$variants.isEmpty()) {
            if (RegistryNamespaced.replacedBy(item) instanceof Item original && original != item) return toModern(original, count, meta);
            LOG.debug("ItemStack created for unregistered legacy item {}", item);
            var probe = new net.minecraft.world.item.ItemStack(Items.BARRIER, Math.max(count, 1));
            CompatComponents.setLegacyMeta(probe, meta);
            return probe;
        }
        if (wornByDamage(item)) {
            var stack = new net.minecraft.world.item.ItemStack(item.mcc$variants.get(0), count);
            if (meta == Short.MAX_VALUE) CompatComponents.setLegacyMeta(stack, meta);
            else if (meta > 0) stack.setDamageValue(meta);
            return stack;
        }
        net.minecraft.world.item.Item variant = item.mcc$variants.get(meta);
        if (variant != null) return new net.minecraft.world.item.ItemStack(variant, count);
        var stack = new net.minecraft.world.item.ItemStack(item.mcc$variants.values().iterator().next(), count);
        CompatComponents.setLegacyMeta(stack, meta);
        return stack;
    }

    public static Item legacyItemOf(net.minecraft.world.item.ItemStack stack) {
        net.minecraft.world.item.Item modern = stack.getItem();
        if (modern instanceof LegacyItemHolder h) return (Item) h.legacyItem();
        return legacyOfModern(modern);
    }

    /**
     * The answers of {@link #legacyOfModern} (modern item -> its legacy wrapper), read without the lock: every legacy view of a
     * vanilla or modern-mod stack asks (HUD overlays, tooltips and item renderers wrap stacks every frame).
     * (The cache is declared next to BY_NAME.)
     */
    private static Item legacyOfModern(net.minecraft.world.item.Item modern) {
        // Splash was the high damage bit of the same potion item, not a separate registry entry.
        if (modern == Items.SPLASH_POTION) modern = Items.POTION;
        if (!dev.modding.legacyconnector.core.perf.Perf.ITEM_LOOKUP_CACHE) {
            Item known = LEGACY_OF_MODERN.get(modern);
            if (known != null) return known;
            return legacyOfModernLocked(modern);
        }
        // perf.itemLookupCache: the answer kept on the modern item (asked for every equipment slot of every living entity each tick
        // and for every inventory stack DragonAPI's events wrap: the map lookup was ~1% of the ATM10 server thread)
        var slot = (dev.modding.legacyconnector.core.perf.LegacySlot) modern;
        int generation = cacheGeneration;
        if (slot.legacyconnector$slot1710() instanceof KnownLegacy k && k.generation == generation) return k.item;
        Item known = LEGACY_OF_MODERN.get(modern);
        if (known == null) known = legacyOfModernLocked(modern);
        if (known != null) slot.legacyconnector$setSlot1710(new KnownLegacy(generation, known));
        return known;
    }

    private static synchronized Item legacyOfModernLocked(net.minecraft.world.item.Item modern) {
        Item found = legacyOfModernUncached(modern);
        if (found != null) LEGACY_OF_MODERN.put(modern, found);
        return found;
    }

    private static final String SPAWN_EGG = "minecraft:spawn_egg";

    private static Item legacyOfModernUncached(net.minecraft.world.item.Item modern) {
        // every egg with a legacy entity id is 1.7.10's spawn_egg (its damage the id: legacyDamage)
        if (modern instanceof net.minecraft.world.item.SpawnEggItem egg && SpawnEggIds.legacyId(egg) >= 0) {
            Item spawnEgg = BY_NAME.get(SPAWN_EGG);
            if (spawnEgg != null) return spawnEgg;
        }
        // a vanilla item a mod's own item stands for (a mod's mutton) is that mod item to legacy code, so the mod's own checks still match
        Item standIn = VanillaEquivalents.legacyItem(modern);
        if (standIn != null) return standIn;
        Object[] reverse = vanillaReverse(modern);
        if (reverse != null) return (Item) reverse[0];
        ResourceLocation rl = BuiltInRegistries.ITEM.getKey(modern);
        String name = rl.toString();
        Item existing = BY_NAME.get(name);
        if (existing != null) return existing;
        Item wrapper;
        if (modern instanceof net.minecraft.world.item.BlockItem bi) {
            Block block = BlockBridge.legacyBlock(bi.getBlock().defaultBlockState());
            wrapper = new ItemBlock(new VanillaInfo(name, -1, modern), block);
            // the same item and block pair fromBlock makes, whichever is asked first
            if (block != null && block.mcc$vanilla != null && block.mcc$vanilla.legacyId() < 0 && !BLOCK_ITEMS.containsKey(block)) {
                BLOCK_ITEMS.put(block, wrapper);
                ITEM_BLOCKS.put(wrapper, block);
            }
        } else if (modern instanceof net.minecraft.world.item.ArmorItem) {
            // modern armor (netherite, other mods' suits) is an ItemArmor to legacy code: `instanceof ItemArmor` checks (HBM's armor table) pass
            wrapper = new legacyconnector.v1_7_10.net.minecraft.item.ItemArmor(new VanillaInfo(name, -1, modern));
        } else {
            Item tool = modernTool(modern, name);
            wrapper = tool != null ? tool : new Item(new VanillaInfo(name, -1, modern));
        }
        index(name, -1, wrapper);
        return wrapper;
    }

    /**
     * A modern tool 1.7.10 did not have (netherite tools, other mods' tools) as the legacy tool class of its kind, as the vanilla
     * tools are: legacy code tells tools apart with {@code instanceof ItemPickaxe} and the like (Thaumcraft's arcane bore only takes
     * an ItemPickaxe, so a netherite pickaxe was refused). Null for anything else.
     */
    private static Item modernTool(net.minecraft.world.item.Item modern, String name) {
        VanillaInfo info = new VanillaInfo(name, -1, modern);
        if (modern instanceof net.minecraft.world.item.PickaxeItem) return new legacyconnector.v1_7_10.net.minecraft.item.ItemPickaxe(info);
        if (modern instanceof net.minecraft.world.item.AxeItem) return new legacyconnector.v1_7_10.net.minecraft.item.ItemAxe(info);
        if (modern instanceof net.minecraft.world.item.ShovelItem) return new legacyconnector.v1_7_10.net.minecraft.item.ItemSpade(info);
        if (modern instanceof net.minecraft.world.item.HoeItem) return new legacyconnector.v1_7_10.net.minecraft.item.ItemHoe(info);
        if (modern instanceof net.minecraft.world.item.SwordItem) return new legacyconnector.v1_7_10.net.minecraft.item.ItemSword(info);
        if (modern instanceof net.minecraft.world.item.ShearsItem) return new legacyconnector.v1_7_10.net.minecraft.item.ItemShears(info);
        return null;
    }

    /** modern vanilla item -> {legacy wrapper, meta}; built from every vanilla legacy name at metadata 0-15. */
    /** Whether a modern vanilla item has a 1.7.10 counterpart (VanillaEquivalents: only items 1.7.10 lacked can stand for a mod's own). */
    static boolean hasLegacyVanilla(net.minecraft.world.item.Item modern) {
        return vanillaReverse(modern) != null;
    }

    private static Object[] vanillaReverse(net.minecraft.world.item.Item modern) {
        Object[] subtype = SUBTYPE_REVERSE.get(modern);
        if (subtype != null) return subtype;
        Map<net.minecraft.world.item.Item, Object[]> reverse = vanillaReverse;
        if (reverse == null) reverse = buildVanillaReverse();
        return reverse.get(modern);
    }

    /**
     * Builds the table into a map of its own and publishes it whole: stacks are converted on the server thread, the render thread and generation
     * threads (chest loot), and filling the shared map in place let a second thread read it half built (a vanilla item with no legacy
     * counterpart) or corrupt it. No lock: two threads arriving together each build the same table and one copy is kept.
     */
    private static Map<net.minecraft.world.item.Item, Object[]> buildVanillaReverse() {
        Map<net.minecraft.world.item.Item, Object[]> rev = new IdentityHashMap<>();
        ensureVanilla();
        BlockBridge.byId(0); // vanilla block wrappers exist
        List<String> names = new ArrayList<>();
        for (String n : BY_NAME.keySet()) if (n.startsWith("minecraft:") && BY_NAME.get(n).mcc$vanilla != null && BY_NAME.get(n).mcc$vanilla.legacyId() >= 0) names.add(n);
        for (var e : VanillaFlattening.reverseItems(names).entrySet()) {
            rev.put(e.getKey(), new Object[] {BY_NAME.get((String) e.getValue()[0]), e.getValue()[1]});
        }
        // The four dyes 1.14 split off ink sac, cocoa beans, lapis and bone meal stand for the 1.7.10 dye damages of those four
        // (Traincraft paints a train when the dye's damage is the colour's: a modern blue dye read as damage 0 painted nothing).
        Item dyeItem = BY_NAME.get("minecraft:dye");
        if (dyeItem != null) {
            rev.putIfAbsent(Items.BLACK_DYE, new Object[] {dyeItem, 0});
            rev.putIfAbsent(Items.BROWN_DYE, new Object[] {dyeItem, 3});
            rev.putIfAbsent(Items.BLUE_DYE, new Object[] {dyeItem, 4});
            rev.putIfAbsent(Items.WHITE_DYE, new Object[] {dyeItem, 15});
        }
        // Block items of vanilla blocks without an Items field ("stone", "wool", ...).
        for (int id = 1; id < 256; id++) {
            Block b = BlockBridge.byId(id);
            if (b == null || b.mcc$vanilla == null) continue;
            String n = b.mcc$vanilla.legacyName();
            for (int meta = 0; meta < 16; meta++) {
                net.minecraft.world.item.Item it = vanillaItem(n, meta);
                if (it == Items.AIR || rev.containsKey(it)) continue;
                rev.put(it, new Object[] {fromBlock(b), meta});
            }
        }
        // a deepslate ore is the stone ore to legacy code (the stack itself stays the deepslate one)
        for (var e : new ArrayList<>(rev.entrySet())) {
            net.minecraft.world.item.Item deep = VanillaFlattening.deepslateOreItem(e.getKey());
            if (deep != null) rev.put(deep, e.getValue());
        }
        Map<net.minecraft.world.item.Item, Object[]> published = vanillaReverse;
        if (published != null) return published;
        if (!rev.isEmpty()) vanillaReverse = rev; // empty: asked before the vanilla wrappers exist, built again on the next call
        return rev;
    }

    /** Whether the stack's damage is wear; an unbreakable tool keeps the damage it had, though the game no longer calls it damageable. */
    private static boolean hasDurability(net.minecraft.world.item.ItemStack stack) {
        return stack.isDamageableItem() || stack.getTag() != null && stack.getTag().getBoolean("Unbreakable") && stack.getMaxDamage() > 0;
    }

    public static int legacyDamage(Item item, net.minecraft.world.item.ItemStack stack) {
        if (CompatComponents.hasLegacyMeta(stack)) return CompatComponents.getLegacyMeta(stack);
        if (item == null) return 0;
        if (stack.getItem() instanceof net.minecraft.world.item.PotionItem && !(stack.getItem() instanceof LegacyItemHolder)) {
            int value = Brewing1710.valueOf(stack);
            if (value >= 0) return value;
        }
        if (stack.getItem() instanceof net.minecraft.world.item.MapItem) {
            CompoundTag tag = stack.getTag();
            return tag != null && tag.contains("map", 99) ? tag.getInt("map") : 0;
        }
        if (stack.getItem() instanceof LegacyItemHolder h) {
            return wornByDamage(item) ? stack.getDamageValue() : h.legacyMeta();
        }
        if (hasDurability(stack)) return stack.getDamageValue();
        if (stack.getItem() instanceof net.minecraft.world.item.SpawnEggItem egg && item.mcc$vanilla != null && SPAWN_EGG.equals(item.mcc$vanilla.legacyName())) {
            int id = SpawnEggIds.legacyId(egg);
            if (id >= 0) return id;
        }
        Object[] reverse = vanillaReverse(stack.getItem());
        return reverse != null ? (Integer) reverse[1] : 0;
    }

    public static net.minecraft.world.item.ItemStack upgradeVariant(Item item, net.minecraft.world.item.ItemStack stack) {
        if (item == null || item.mcc$vanilla != null || stack.isEmpty()) return stack;
        if (stack.is(Items.BARRIER) && item != discovering && !item.mcc$variants.isEmpty()) {
            int pm = CompatComponents.hasLegacyMeta(stack) ? CompatComponents.getLegacyMeta(stack) : 0;
            net.minecraft.world.item.ItemStack real = toModern(item, stack.getCount(), pm);
            if (real.is(Items.BARRIER) || real.isEmpty()) return stack;
            net.minecraft.world.item.ItemStack moved = transmuteCopy(stack, real.getItem(), stack.getCount());
            if (CompatComponents.hasLegacyMeta(real)) CompatComponents.setLegacyMeta(moved, CompatComponents.getLegacyMeta(real));
            else CompatComponents.removeLegacyMeta(moved);
            return moved;
        }
        if (!(stack.getItem() instanceof LegacyItemHolder holder)) return stack;
        var standsFor = VanillaEquivalents.item(item);
        if (standsFor != null) {
            net.minecraft.world.item.ItemStack moved = transmuteCopy(stack, standsFor, stack.getCount());
            CompatComponents.removeLegacyMeta(moved);
            return moved;
        }
        if (item instanceof ItemBlock ib && ib.mcc$block() != null) {
            int pm = CompatComponents.hasLegacyMeta(stack) ? CompatComponents.getLegacyMeta(stack) : holder.legacyMeta();
            var vanilla = VanillaEquivalents.item(ib.mcc$block(), pm);
            if (vanilla != null) {
                net.minecraft.world.item.ItemStack moved = transmuteCopy(stack, vanilla, stack.getCount());
                CompatComponents.removeLegacyMeta(moved);
                return moved;
            }
        }
        if (!CompatComponents.hasLegacyMeta(stack)) return stack;
        int meta = CompatComponents.getLegacyMeta(stack);
        net.minecraft.world.item.Item variant = item.mcc$variants.get(meta);
        if (variant == null || variant == stack.getItem()) return stack;
        net.minecraft.world.item.ItemStack moved = transmuteCopy(stack, variant, stack.getCount());
        CompatComponents.removeLegacyMeta(moved);
        return moved;
    }

    public static void adoptInPlace(net.minecraft.world.item.ItemStack target, net.minecraft.world.item.ItemStack source) {
        if (target == source || target.isEmpty() || source.isEmpty()) return;
        CompatComponents.switchVariant(target, source.getItem());
        target.setTag(source.hasTag() ? source.getTag().copy() : null);
    }

    public static net.minecraft.world.item.ItemStack withLegacyDamage(Item item, net.minecraft.world.item.ItemStack stack, int damage) {
        if (item != null && item.mcc$vanilla != null && !stack.isEmpty() && damage != Short.MAX_VALUE && damage != legacyDamage(item, stack)
                && (stack.is(Items.POTION) || stack.is(Items.SPLASH_POTION))) {
            net.minecraft.world.item.ItemStack potion = Brewing1710.stackOf(damage);
            potion.setCount(stack.getCount());
            return potion;
        }
        boolean mapWildcard = stack.getItem() instanceof net.minecraft.world.item.MapItem
                && (!CompatComponents.hasLegacyMeta(stack) || CompatComponents.getLegacyMeta(stack) == Short.MAX_VALUE);
        if (mapWildcard) {
            if (damage == Short.MAX_VALUE) {
                CompatComponents.setLegacyMeta(stack, damage);
                return stack;
            }
            CompatComponents.removeLegacyMeta(stack);
            stack.getOrCreateTag().putInt("map", Math.max(0, damage));
            return stack;
        }
        if (hasDurability(stack)) {
            if (damage == Short.MAX_VALUE) {
                CompatComponents.setLegacyMeta(stack, damage);
                return stack;
            }
            CompatComponents.removeLegacyMeta(stack);
            stack.setDamageValue(Math.max(0, damage));
            return stack;
        }
        if (item == null || legacyDamage(item, stack) == damage) return stack;
        net.minecraft.world.item.ItemStack replacement = toModern(item, stack.getCount(), damage);
        if (replacement.getItem() == stack.getItem()) {
            if (CompatComponents.hasLegacyMeta(replacement)) CompatComponents.setLegacyMeta(stack, CompatComponents.getLegacyMeta(replacement));
            else CompatComponents.removeLegacyMeta(stack);
            return stack;
        }
        net.minecraft.world.item.ItemStack moved = transmuteCopy(stack, replacement.getItem(), stack.getCount());
        if (CompatComponents.hasLegacyMeta(replacement)) CompatComponents.setLegacyMeta(moved, CompatComponents.getLegacyMeta(replacement));
        else CompatComponents.removeLegacyMeta(moved);
        return moved;
    }

    // ------------------------------------------------------------------ legacy NBT format

    /** 1.7.10 layout {id:short, Count:byte, Damage:short, tag:{}} plus the modern item name for portability. */
    public static void writeLegacyNBT(ItemStack stack, NBTTagCompound nbt) {
        int numeric = idOf(stack.getItem());
        nbt.setShort("id", (short) numeric);
        nbt.setByte("Count", (byte) stack.mcc$count());
        nbt.setShort("Damage", (short) stack.mcc$legacyDamage()); // the field, as 1.7.10's writeToNBT
        // a stack of size 0 keeps its item (its modern stack is empty and names air: read back, the stack was air)
        nbt.setString("mcc:item", BuiltInRegistries.ITEM.getKey(stack.mcc$displayStack().getItem()).toString());
        String legacyName = nameOf(stack.getItem());
        if (legacyName != null) nbt.setString("mcc:legacy", legacyName);
        if (stack.hasTagCompound()) nbt.setTag("tag", stack.getTagCompound().copy());
    }

    public static ItemStack readLegacyNBT(NBTTagCompound nbt) {
        Item item = null;
        if (nbt.hasKey("mcc:legacy")) item = byName(nbt.getString("mcc:legacy"));
        // "minecraft:air": a stack of size 0 written before its item was kept (see writeLegacyNBT); the numeric id still names it
        if (item == null && nbt.hasKey("mcc:item") && !"minecraft:air".equals(nbt.getString("mcc:item"))) {
            ResourceLocation rl = ResourceLocation.tryParse(nbt.getString("mcc:item"));
            if (rl != null && BuiltInRegistries.ITEM.containsKey(rl)) item = legacyOfModern(dev.modding.legacyconnector.core.host.HostRegistries.get(BuiltInRegistries.ITEM, rl));
        }
        if (item == null && nbt.getTagId("id") == 8) item = byName(nbt.getString("id"));
        if (item == null) item = byId(nbt.getShort("id"));
        if (item == null) return null;
        ItemStack stack = new ItemStack(item, nbt.getByte("Count"), Math.max(0, nbt.getShort("Damage")));
        if (nbt.hasKey("tag", 10)) stack.setTagCompound((NBTTagCompound) nbt.getCompoundTag("tag").copy());
        return stack;
    }

    /** 1.7.10 numeric enchantment ids by modern enchantment path. */
    private static final Map<String, Integer> ENCHANT_IDS = Map.ofEntries(
            Map.entry("protection", 0), Map.entry("fire_protection", 1), Map.entry("feather_falling", 2), Map.entry("blast_protection", 3),
            Map.entry("projectile_protection", 4), Map.entry("respiration", 5), Map.entry("aqua_affinity", 6), Map.entry("thorns", 7),
            Map.entry("sharpness", 16), Map.entry("smite", 17), Map.entry("bane_of_arthropods", 18), Map.entry("knockback", 19),
            Map.entry("fire_aspect", 20), Map.entry("looting", 21), Map.entry("efficiency", 32), Map.entry("silk_touch", 33),
            Map.entry("unbreaking", 34), Map.entry("fortune", 35), Map.entry("power", 48), Map.entry("punch", 49), Map.entry("flame", 50),
            Map.entry("infinity", 51), Map.entry("luck_of_the_sea", 61), Map.entry("lure", 62));

    /**
     * Mirrors the legacy ench / StoredEnchantments list of a stack into the modern enchantment component for the vanilla
     * enchantments (numeric ids), so tooltips, the anvil and combat see what legacy code (ItemStack.addEnchantment,
     * EnchantmentHelper.setEnchantments, chest loot) added. Mod enchantments stay in the tag only.
     */
    public static void syncEnchantments(ItemStack legacy, boolean stored) {
        try {
            if (legacy == null) return;
            NBTTagCompound tag = legacy.getTagCompound();
            String key = stored ? "StoredEnchantments" : "ench";
            if (tag == null || !tag.hasKey(key, 9)) return;
            NBTTagList list = tag.getTagList(key, 10);
            Map<Enchantment, Integer> out = new LinkedHashMap<>();
            for (int i = 0; i < list.tagCount(); i++) {
                NBTTagCompound e = list.getCompoundTagAt(i);
                int id = e.getShort("id");
                String path = null;
                for (var en : ENCHANT_IDS.entrySet()) if (en.getValue() == id) path = en.getKey();
                if (path == null) continue;
                Enchantment modern = BuiltInRegistries.ENCHANTMENT.getOptional(new ResourceLocation("minecraft", path)).orElse(null);
                if (modern != null) out.put(modern, Math.max(1, (int) e.getShort("lvl")));
            }
            EnchantmentHelper.setEnchantments(out, legacy.mcc$modern());
        } catch (Throwable t) {
            // best effort: the legacy tag stays the source of truth
        }
    }

    public static NBTTagList legacyEnchantments(net.minecraft.world.item.ItemStack stack) {
        NBTTagList list = new NBTTagList();
        Map<Enchantment, Integer> enchants = EnchantmentHelper.getEnchantments(stack);
        for (var entry : enchants.entrySet()) {
            ResourceLocation key = BuiltInRegistries.ENCHANTMENT.getKey(entry.getKey());
            Integer id = key != null && "minecraft".equals(key.getNamespace()) ? ENCHANT_IDS.get(key.getPath()) : null;
            if (id == null) continue;
            NBTTagCompound e = new NBTTagCompound();
            e.setShort("id", id.shortValue());
            e.setShort("lvl", entry.getValue().shortValue());
            list.appendTag(e);
        }
        return list.tagCount() == 0 ? null : list;
    }

    // ------------------------------------------------------------------ lookups

    public static synchronized Item byName(String name) {
        ensureVanilla();
        String full = name.indexOf(':') < 0 ? "minecraft:" + name : name;
        Item i = BY_NAME.get(full);
        if (i != null) return i;
        Item ci = BY_NAME.getIgnoreCase(full);
        if (ci != null) return ci;
        Block b = BlockBridge.byName(full);
        if (b != null) return fromBlock(b);
        ResourceLocation rl = ResourceLocation.tryParse(full.toLowerCase(java.util.Locale.ROOT));
        if (rl != null && BuiltInRegistries.ITEM.containsKey(rl)) return legacyOfModern(dev.modding.legacyconnector.core.host.HostRegistries.get(BuiltInRegistries.ITEM, rl));
        return null;
    }

    public static synchronized String nameOf(Item item) {
        String n = NAMES.get(item);
        if (n != null) return n;
        return item != null && item.mcc$vanilla != null ? item.mcc$vanilla.legacyName() : null;
    }

    /**
     * The legacy id of an item. Registered ids live on the item too (written with IDS, never removed), and a modern-only item's id is
     * remembered on it until ids or registries change ({@link IdCache}), so the common cases take no lock. Same answers as
     * {@link #idOfLocked}, in the same order: the item's own id, its block's registered id, then the modern-only id.
     */
    public static int idOf(Item item) {
        if (item == null) return idOfLocked(null);
        int registered = item.mcc$registeredIdPlusOne;
        if (registered != 0) return registered - 1;
        if (item instanceof ItemBlock ib) {
            int block = BlockBridge.registeredIdOf(ib.mcc$block());
            if (block >= 0) return block;
        }
        int gen = IdCache.generation();
        int cached = IdCache.read(item.mcc$modernIdCache, gen);
        if (cached != Integer.MIN_VALUE) return cached;
        int id = idOfLocked(item);
        // only a modern wrapper's answer depends on nothing but the registries and the name tables (IdCache's generation)
        if (item.mcc$vanilla != null && item.mcc$vanilla.legacyId() < 0) item.mcc$modernIdCache = IdCache.pack(gen, id);
        return id;
    }

    private static synchronized int idOfLocked(Item item) {
        Integer id = IDS.get(item);
        if (id != null) return id;
        if (item instanceof ItemBlock ib) {
            int block = BlockBridge.registeredIdOf(ib.mcc$block());
            if (block >= 0) return block;
        }
        int modernOnly = modernOnlyId(item);
        if (modernOnly < 0 && item instanceof ItemBlock ib && ib.mcc$block() != null && ib.mcc$block().mcc$vanilla != null
                && ib.mcc$block().mcc$vanilla.legacyId() < 0) {
            // the item of a modern block that has none (frosted ice, end gateway, flowing kelp): the block's own modern-only id, which
            // byId resolves back to this item; -1 made Thaumcraft's Thaumometer look up a null item and poison its aspect table
            return BlockBridge.idOf(ib.mcc$block());
        }
        return modernOnly;
    }

    /** {@link #MODERN_ID_BASE} plus the modern registry id for a wrapper of a modern-only item, else -1. */
    private static int modernOnlyId(Item item) {
        if (item == null || item.mcc$vanilla == null || item.mcc$vanilla.legacyId() >= 0) return -1;
        if (!(item.mcc$vanilla.modern() instanceof net.minecraft.world.item.Item modern) || modern == Items.AIR) return -1;
        int raw = BuiltInRegistries.ITEM.getId(modern);
        return raw < 0 ? -1 : MODERN_ID_BASE + raw;
    }

    /**
     * The id of a modern-only block. Like a 1.7.10 ItemBlock and its block, it is its item's id when that item resolves back to
     * the block (beehive, bee nest); blocks that share another block's item or have none (wall signs and banners, coloured
     * beds whose item is the legacy bed, bubble columns) get {@link BlockBridge#MODERN_BLOCK_ID_BASE} plus the modern block
     * registry id, so Block.getBlockById returns the same block.
     */
    static synchronized int modernOnlyBlockId(Block block) {
        int id = modernOnlyId(fromBlock(block));
        if (id >= 0 && blockOf(byId(id)) == block) return id;
        if (!(block.mcc$vanilla.modern() instanceof net.minecraft.world.level.block.Block modern)) return -1;
        int raw = BuiltInRegistries.BLOCK.getId(modern);
        return raw < 0 ? -1 : BlockBridge.MODERN_BLOCK_ID_BASE + raw;
    }

    public static synchronized Item byId(int id) {
        ensureVanilla();
        Item i = BY_ID.get(id);
        if (i != null) return i;
        Block b = BlockBridge.registeredById(id);
        if (b != null) return fromBlock(b);
        if (id >= MODERN_ID_BASE && id < BlockBridge.MODERN_BLOCK_ID_BASE) {
            net.minecraft.world.item.Item modern = BuiltInRegistries.ITEM.byId(id - MODERN_ID_BASE);
            if (modern != null && modern != Items.AIR && !(modern instanceof LegacyItemHolder)) {
                Item wrapper = legacyOfModern(modern);
                if (modernOnlyId(wrapper) == id) return wrapper;
            }
        }
        return null;
    }

    public static synchronized Item fromBlock(Block block) {
        if (block == null) return null;
        Item i = BLOCK_ITEMS.get(block);
        if (i != null) return i;
        if (block.mcc$vanilla == null) {
            // a block a mod swapped in for a registered one (HEE's dragon egg) has the replaced block's item
            return RegistryNamespaced.replacedBy(block) instanceof Block original && original != block ? fromBlock(original) : null;
        }
        String name = block.mcc$vanilla.legacyName();
        Item existing = BY_NAME.get(name);
        if (existing instanceof ItemBlock) {
            BLOCK_ITEMS.put(block, existing);
            return existing;
        }
        BlockStateHolder probe = new BlockStateHolder(block);
        // 1.7.10 has an ItemBlock for every block but air, including the ones modern Minecraft has no item for
        // (water, lava, fire, portals); mods enumerate them and reject a null item.
        if (probe.modernItem() == Items.AIR && name.equals("minecraft:air")) return null;
        VanillaInfo info = new VanillaInfo(name, block.mcc$vanilla.legacyId(), block.mcc$vanilla.legacyId() < 0 ? probe.modernItem() : null);
        // the class 1.7.10 gave the block's item: mods cast to it and read or edit its fields (a flower subtype renamed "rose")
        ItemBlock wrapper = vanillaItemBlock(name, info, block);
        BLOCK_ITEMS.put(block, wrapper);
        ITEM_BLOCKS.put(wrapper, block);
        if (!BY_NAME.containsKey(name)) index(name, block.mcc$vanilla.legacyId(), wrapper);
        return wrapper;
    }

    /** A vanilla block's item as an instance of the class 1.7.10 registered for it (Item.registerItems), else a plain ItemBlock. */
    private static ItemBlock vanillaItemBlock(String name, VanillaInfo info, Block block) {
        String[] subtypes = multiTextureNames(name);
        if (subtypes != null) return new legacyconnector.v1_7_10.net.minecraft.item.ItemMultiTexture(info, block, subtypes);
        return switch (name) {
            case "minecraft:grass", "minecraft:vine" -> new legacyconnector.v1_7_10.net.minecraft.item.ItemColored(info, block, null);
            case "minecraft:tallgrass" -> new legacyconnector.v1_7_10.net.minecraft.item.ItemColored(info, block, new String[] {"shrub", "grass", "fern"});
            case "minecraft:waterlily" -> new legacyconnector.v1_7_10.net.minecraft.item.ItemLilyPad(info, block);
            case "minecraft:leaves", "minecraft:leaves2" -> block instanceof legacyconnector.v1_7_10.net.minecraft.block.BlockLeaves leaves
                    ? new legacyconnector.v1_7_10.net.minecraft.item.ItemLeaves(info, leaves) : new ItemBlock(info, block);
            case "minecraft:double_plant" -> new legacyconnector.v1_7_10.net.minecraft.item.ItemDoublePlant(info, block,
                    legacyconnector.v1_7_10.net.minecraft.block.BlockDoublePlant.field_149892_a);
            case "minecraft:wool", "minecraft:carpet", "minecraft:stained_hardened_clay", "minecraft:stained_glass", "minecraft:stained_glass_pane" ->
                    new legacyconnector.v1_7_10.net.minecraft.item.ItemCloth(info, block);
            case "minecraft:stone_slab", "minecraft:double_stone_slab", "minecraft:wooden_slab", "minecraft:double_wooden_slab" ->
                    new legacyconnector.v1_7_10.net.minecraft.item.ItemSlab(info, block);
            case "minecraft:anvil" -> new legacyconnector.v1_7_10.net.minecraft.item.ItemAnvilBlock(info, block);
            case "minecraft:piston", "minecraft:sticky_piston" -> new legacyconnector.v1_7_10.net.minecraft.item.ItemPiston(info, block);
            case "minecraft:snow_layer" -> new legacyconnector.v1_7_10.net.minecraft.item.ItemSnow(info, block);
            default -> new ItemBlock(info, block);
        };
    }

    /**
     * The subtype names of a vanilla block whose 1.7.10 item was an ItemMultiTexture (Item.registerItems), else null. The flowers share the
     * block's own name arrays, as in 1.7.10, so a mod that renames a subtype in one sees it in the other.
     */
    private static String[] multiTextureNames(String name) {
        String[] woods = {"oak", "spruce", "birch", "jungle", "acacia", "big_oak"};
        return switch (name) {
            case "minecraft:dirt" -> new String[] {"default", "default", "podzol"};
            case "minecraft:planks", "minecraft:sapling" -> woods;
            case "minecraft:sand" -> new String[] {"default", "red"};
            case "minecraft:log" -> new String[] {"oak", "spruce", "birch", "jungle"};
            case "minecraft:log2" -> new String[] {"acacia", "big_oak"};
            case "minecraft:sandstone" -> new String[] {"default", "chiseled", "smooth"};
            case "minecraft:yellow_flower" -> legacyconnector.v1_7_10.net.minecraft.block.BlockFlower.field_149858_b;
            case "minecraft:red_flower" -> legacyconnector.v1_7_10.net.minecraft.block.BlockFlower.field_149859_a;
            case "minecraft:stonebrick" -> new String[] {"default", "mossy", "cracked", "chiseled"};
            case "minecraft:monster_egg" -> new String[] {"stone", "cobble", "brick", "mossybrick", "crackedbrick", "chiseledbrick"};
            case "minecraft:cobblestone_wall" -> new String[] {"normal", "mossy"};
            case "minecraft:quartz_block" -> new String[] {"default", "chiseled", "lines"};
            default -> null;
        };
    }

    private record BlockStateHolder(Block block) {
        net.minecraft.world.item.Item modernItem() {
            return BlockBridge.toModern(block, 0).getBlock().asItem();
        }
    }

    /**
     * A registry swap put {@code replacement} in {@code original}'s place: the original's item (its modern item unchanged) is the
     * replacement's, and its item block points at the replacement unless the mod already pointed it elsewhere. Answers the item, or null.
     */
    public static synchronized Item adoptBlock(Block original, Block replacement) {
        Item item = BLOCK_ITEMS.get(original);
        if (item == null) return null;
        BLOCK_ITEMS.put(replacement, item);
        if (ITEM_BLOCKS.get(item) == original) ITEM_BLOCKS.put(item, replacement);
        if (item instanceof ItemBlock ib && ib.mcc$block() == original) ib.mcc$setBlock(replacement);
        cacheGeneration++;
        return item;
    }

    /** Replaced mod items (registry or id-table swaps) to the item that runs in their place: {@link #adoptModItem}. */
    private static final Map<Item, Item> RUNS_AS = new IdentityHashMap<>();
    /** Swapped items whose default components follow the replacement at {@link #onModifyDefaultComponents}. */
    private static final Map<Item, Item> SWAPPED_DEFAULTS = new IdentityHashMap<>();
    /** Set once NeoForge has built the items' default components: a later swap keeps the original's. */
    private static volatile boolean defaultsBuilt;

    /**
     * Makes {@code replacement} run in place of {@code original}, a mod item already hosted by modern items: a mod wrote its own item object over
     * another mod's (a 1.7.10 registry write, a 1.6.4 {@code Item.itemsList} store or construct on a cleared id), and the game then ran the new
     * object everywhere. Every modern item of the original (its variants, a deepslate ore's item) is rebound to the replacement
     * ({@link LegacyItemAdapter#rebind}); the name, id, block and lookup tables answer the replacement. The modern items, their ids and every stack
     * stay, so worlds are unaffected. What the replacement's constructor set that the modern item fixed at registration (stack size, durability)
     * follows it while the default components are still open (they are built after common setup); attack and armor modifiers stay the original's.
     * False when there is nothing to rebind (the original has no modern item, or the replacement has its own).
     */
    public static boolean adoptModItem(Item replacement, Item original) {
        List<net.minecraft.world.item.Item> hosts = new ArrayList<>();
        String name;
        synchronized (ItemBridge.class) {
            if (replacement == original || original.mcc$vanilla != null || replacement.mcc$vanilla != null || !replacement.mcc$variants.isEmpty()) return false;
            java.util.Set<net.minecraft.world.item.Item> seen = Collections.newSetFromMap(new IdentityHashMap<>());
            seen.addAll(original.mcc$variants.values());
            for (var modern : BuiltInRegistries.ITEM) if (modern instanceof LegacyItemHolder h && h.legacyItem() == original) seen.add(modern);
            for (var modern : seen) {
                if (modern instanceof LegacyItemAdapter a && a.legacyItem() == original) a.rebind(replacement);
                else if (modern instanceof LegacyBlockItemAdapter a && a.legacyItem() == original) a.rebind(replacement);
                else continue;
                hosts.add(modern);
            }
            if (hosts.isEmpty()) return false;
            replacement.mcc$variants.putAll(original.mcc$variants);
            RUNS_AS.replaceAll((from, to) -> to == original ? replacement : to);
            RUNS_AS.put(original, replacement);
            name = NAMES.get(original);
            if (name != null) {
                BY_NAME.put(name, replacement);
                NAMES.put(replacement, name);
            }
            Integer id = IDS.get(original);
            if (id != null) {
                BY_ID.put(id, replacement);
                IDS.put(replacement, id);
                replacement.mcc$registeredIdPlusOne = id + 1;
            }
            int at = MOD_ITEMS.indexOf(original);
            if (at >= 0) MOD_ITEMS.set(at, replacement);
            Block block = ITEM_BLOCKS.get(original);
            if (block != null) {
                ITEM_BLOCKS.put(replacement, block);
                if (BLOCK_ITEMS.get(block) == original) BLOCK_ITEMS.put(block, replacement);
            }
            Runnable grow = GROWERS.get(original);
            if (grow != null) GROWERS.put(replacement, grow);
            if (!defaultsBuilt) {
                SWAPPED_DEFAULTS.put(original, replacement);
            } else {
                // 1.20.1 items do not have default DataComponents; late swaps update adapter callbacks directly
                lateSwaps = true;
            }
            LEGACY_OF_MODERN.clear();
            cacheGeneration++;
            IdCache.invalidate();
        }
        var active = LegacyModContainer1710.active();
        String by = active != null ? active.getModId() : String.valueOf(BlockBridge.modIdOf(replacement.getClass()));
        LOG.info("Registry swap: item {} now runs {} in place of {} (by {}; {} modern item(s){})", name != null ? name : "(unnamed)",
                replacement.getClass().getName(), original.getClass().getName(), by, hosts.size(),
                original.getClass().isInstance(replacement) ? "" : "; not a subclass: every hook was read again from its class");
        if (defaultsBuilt && wornByDamage(original) != wornByDamage(replacement)) {
            // ItemStack.isDamageableItem reads the stack's own component map, whose defaults are fixed when the stack is made
            LOG.warn("Registry swap of item {}: stacks made before the swap keep whether they wear by damage (the swap came after the items' default"
                    + " components were built)", name != null ? name : original.getClass().getName());
        }
        return true;
    }

    private static volatile boolean lateSwaps;

    /**
     * Forge 1.20.1 game bus: supplies legacy weapon attack damage/speed and legacy armor protection/attributes
     * for {@link LegacyItemHolder} items.
     */
    public static void onAttributeModifiers(net.minecraftforge.event.ItemAttributeModifierEvent event) {
        var stack = event.getItemStack();
        if (!(stack.getItem() instanceof LegacyItemHolder holder)) return;
        Item item = runningAs((Item) holder.legacyItem());
        if (item == null) return;
        net.minecraft.world.entity.EquipmentSlot slot = event.getSlotType();
        if (item instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemArmor armor && armor.armorType >= 0 && armor.armorType < 4) {
            net.minecraft.world.entity.EquipmentSlot targetSlot = new net.minecraft.world.entity.EquipmentSlot[] {
                    net.minecraft.world.entity.EquipmentSlot.HEAD,
                    net.minecraft.world.entity.EquipmentSlot.CHEST,
                    net.minecraft.world.entity.EquipmentSlot.LEGS,
                    net.minecraft.world.entity.EquipmentSlot.FEET}[armor.armorType];
            if (slot == targetSlot) {
                if (armor.damageReduceAmount > 0) {
                    event.addModifier(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR,
                            new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                                    LEGACY_ARMOR_UUIDS[armor.armorType], "legacy_armor_" + armor.armorType,
                                    armor.damageReduceAmount, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADDITION));
                }
                addArmorAttributeModifiers(item, armor.armorType, event);
            }
        }
        if (slot == net.minecraft.world.entity.EquipmentSlot.MAINHAND) {
            float damage;
            try {
                damage = item.mcc$attackDamage();
            } catch (RuntimeException e) {
                damage = 0;
            }
            damage = attackDamageFromModifiers(item, stack, damage);
            if (damage > 0) {
                double speed = registeredAttackSpeed(item, dev.modding.legacyconnector.core.LegacyConfig.modernWeaponCombat(),
                        dev.modding.legacyconnector.core.LegacyConfig.legacyAttacks());
                boolean sword = item instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemSword
                        && !Double.isNaN(legacyAttackSpeed(item));
                event.addModifier(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE,
                        new net.minecraft.world.entity.ai.attributes.AttributeModifier(BASE_ATTACK_DAMAGE_UUID,
                                "Weapon modifier", sword ? Math.max(0, damage - 1) : damage,
                                net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADDITION));
                if (!Double.isNaN(speed)) {
                    event.addModifier(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED,
                            new net.minecraft.world.entity.ai.attributes.AttributeModifier(BASE_ATTACK_SPEED_UUID,
                                    "Weapon modifier", speed - 4.0D,
                                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADDITION));
                }
            }
        }
    }

    /** The item running in place of {@code item} after swaps ({@link #adoptModItem}), or {@code item} itself. */
    public static synchronized Item runningAs(Item item) {
        return RUNS_AS.getOrDefault(item, item);
    }

    public static synchronized Block blockOf(Item item) {
        return ITEM_BLOCKS.get(item);
    }

    /** Stacks mods publish by name (FML's customItemStacks table), keyed "modid:name". */
    public static synchronized void registerCustomStack(String name, ItemStack stack) {
        var owner = dev.modding.legacyconnector.v1_7_10.LegacyModContainer1710.active();
        String key = (owner != null ? owner.getModId() : "minecraft") + ":" + name;
        CUSTOM_STACKS.put(key, stack);
        CUSTOM_STACKS_ANY_CASE.put(key.toLowerCase(java.util.Locale.ROOT), stack);
        if (name != null && stack != null) legacyconnector.v1_7_10.cpw.mods.fml.common.registry.GameData.mcc$customItemStack(owner != null ? owner.getModId() : "minecraft", name, stack);
    }

    public static synchronized ItemStack customStack(String modId, String name, int size) {
        ItemStack found = CUSTOM_STACKS.get(modId + ":" + name);
        if (found == null) found = CUSTOM_STACKS_ANY_CASE.get((modId + ":" + name).toLowerCase(java.util.Locale.ROOT));
        if (found == null) return null;
        ItemStack copy = found.copy();
        copy.mcc$setCount(size);
        return copy;
    }

    /** Returns the underlying CompoundTag of a legacy NBTTagCompound. */
    static CompoundTag data(NBTTagCompound tag) {
        return tag.mcc$modern();
    }
}
