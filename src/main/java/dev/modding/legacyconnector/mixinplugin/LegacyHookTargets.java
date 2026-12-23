package dev.modding.legacyconnector.mixinplugin;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Which methods the layer put back for legacy mixins are hooked by a mixin of a translated jar. Some put-backs differ from 1.21.1's behaviour (the
 * 1.20.1 body of {@code Sheep.onSheared}): they take the 1.20.1 path only when a legacy mixin targets them, so a pack without one keeps 1.21.1's
 * behaviour and native mods' hooks. {@link LegacyMixinPlugin} records the selectors while Mixin prepares a watched class (before the class exists),
 * so the answer is final by the time the put-back first runs.
 */
public final class LegacyHookTargets {
    /** The classes whose put-backs ask {@link #hooked}: only their mixins are read. */
    static final Set<String> WATCHED = Set.of(
            "net/minecraft/world/entity/animal/Sheep",
            "net/minecraft/server/level/ChunkMap",
            "net/minecraft/world/item/DiggerItem",
            "net/minecraft/world/item/WritableBookItem",
            "net/minecraft/world/item/WrittenBookItem",
            "net/minecraft/world/entity/decoration/HangingEntity",
            "net/minecraft/client/multiplayer/ClientPacketListener",
            // 1.18.2's sendBlockAction sends the packets of breaking a block only when hooked (SendBlockActionLegacy1182Mixin)
            "net/minecraft/client/multiplayer/MultiPlayerGameMode",
            // 1.16.5's updateChunkPos is asked before an entity changes its section only when hooked (EntityChunkPos1165)
            "net/minecraft/server/level/ServerLevel",
            "net/minecraft/client/multiplayer/ClientLevel",
            // Forge's canSustainPlant answers for a block only when hooked (BlockStateSoilLegacy1201Mixin)
            "net/minecraft/world/level/block/Block",
            "mezz/jei/neoforge/platform/FluidHelper",
            "net/neoforged/neoforge/client/ClientHooks",
            // 1.12.2's living entity and Forge's armour formula: the steps run for players and vanilla mobs only when hooked (LivingSteps1122)
            "legacyconnector/v1_12_2/net/minecraft/entity/EntityLivingBase",
            "legacyconnector/v1_12_2/net/minecraftforge/common/ISpecialArmor$ArmorProperties",
            // 1.12.2's enchanting container: the game's table opens it only when a mod gives it slots or values of its own (EnchantingTable1122)
            "legacyconnector/v1_12_2/net/minecraft/inventory/ContainerEnchantment",
            // 1.12.2's enchantment getters: the game asks them only when hooked (EnchantmentGetters1122)
            "legacyconnector/v1_12_2/net/minecraft/enchantment/EnchantmentHelper",
            "legacyconnector/v1_12_2/net/minecraft/enchantment/EnchantmentProtection",
            // the in-place lanes' getters 1.21.1 no longer asks, asked again only when hooked (EnchantmentQueries1201)
            "net/minecraft/world/item/enchantment/EnchantmentHelper",
            "dev/modding/legacyconnector/v1_20_1/migrate/LegacyProtectionEnchantment",
            // the stand-in of PotionUtils: its put-back addPotionTooltip takes the potion items' tooltips only when hooked (PotionTooltipLegacy1201Mixin)
            "dev/modding/legacyconnector/v1_20_1/migrate/LegacyPotionUtils",
            // the put-back ItemStack(CompoundTag): the old form of a stack is made only when hooked (ItemStackNbt.loaded)
            "net/minecraft/world/item/ItemStack",
            // zip packs: 1.21.1 reads through the put-back 1.19.2 reads only when hooked (FilePackResourcesLegacy1201Mixin, LegacyPackReads1201)
            "net/minecraft/server/packs/FilePackResources");

    /**
     * Put-back mixins of the layer applied only when a translated mixin hooks the method they put back: mixin class name -> {owner, name, desc}.
     * Their target is another mod's class (JEI), which a pack without such a hook must get untouched; the put-backs on Minecraft classes stay
     * applied and choose their path at run time ({@link #hooked}).
     */
    static final java.util.Map<String, String[]> ONLY_WHEN_HOOKED = java.util.Map.of(
            "dev.modding.legacyconnector.mixin.JeiFluidHelperTooltipLegacy1201Mixin",
            new String[] {"mezz/jei/neoforge/platform/FluidHelper", "getTooltip",
                    "(Lmezz/jei/api/gui/builder/ITooltipBuilder;Lnet/neoforged/neoforge/fluids/FluidStack;Lnet/minecraft/world/item/TooltipFlag;)V"});

    /** False for a put-back mixin of {@link #ONLY_WHEN_HOOKED} whose method no translated mixin hooks (call after the class's hooks are recorded). */
    static boolean keep(String mixinClassName) {
        String[] t = ONLY_WHEN_HOOKED.get(mixinClassName);
        return t == null || hooked(t[0], t[1], t[2]);
    }

    /** {@code owner.selector} of every injector or overwrite of a translated mixin on a watched class (selector without its owner part). */
    private static final Set<String> HOOKS = ConcurrentHashMap.newKeySet();

    /** {@code target mixin} (internal names) to the names of the methods that mixin hooks or overwrites there. */
    private static final java.util.Map<String, Set<String>> BY_MIXIN = new ConcurrentHashMap<>();

    private LegacyHookTargets() {}

    static boolean watched(String target) {
        return WATCHED.contains(target);
    }

    /** Records what the translated mixin {@code mixin} hooks on {@code target}. */
    static void record(String target, ClassNode mixin) {
        if (mixin == null || mixin.methods == null) return;
        for (MethodNode m : mixin.methods) {
            for (List<AnnotationNode> list : List.of(m.visibleAnnotations == null ? List.<AnnotationNode>of() : m.visibleAnnotations,
                    m.invisibleAnnotations == null ? List.<AnnotationNode>of() : m.invisibleAnnotations)) {
                for (AnnotationNode a : list) {
                    if (a.desc.equals("Lorg/spongepowered/asm/mixin/Overwrite;")) hook(target, mixin.name, m.name + m.desc);
                    Object methods = value(a, "method");
                    if (methods instanceof List<?> l) for (Object s : l) if (s instanceof String sel) hook(target, mixin.name, bare(sel));
                }
            }
        }
    }

    private static void hook(String target, String mixin, String selector) {
        HOOKS.add(target + "." + selector);
        int paren = selector.indexOf('(');
        BY_MIXIN.computeIfAbsent(target + " " + mixin, k -> ConcurrentHashMap.newKeySet()).add(paren < 0 ? selector : selector.substring(0, paren));
    }

    /** Whether any translated mixin hooks a method of {@code owner} (internal name) with one of these names. */
    public static boolean hooksAny(String owner, Set<String> names) {
        for (var e : BY_MIXIN.entrySet()) {
            if (e.getKey().startsWith(owner + " ") && !java.util.Collections.disjoint(e.getValue(), names)) return true;
        }
        return false;
    }

    /** Whether the mixin (class name) hooks methods of {@code owner} (internal name) and all of them are among {@code names}. */
    public static boolean hooksOnly(String owner, String mixin, Set<String> names) {
        Set<String> hooked = BY_MIXIN.get(owner + " " + mixin.replace('.', '/'));
        return hooked != null && names.containsAll(hooked);
    }

    /**
     * True when a translated mixin hooks {@code owner.name} with that descriptor, by its exact selector, its bare name or a wildcard of the name
     * ({@code owner} and {@code desc} internal / descriptor form).
     */
    public static boolean hooked(String owner, String name, String desc) {
        String k = owner + "." + name;
        return HOOKS.contains(k + desc) || HOOKS.contains(k) || HOOKS.contains(k + "*");
    }

    private static String bare(String selector) {
        String s = selector.replace(" ", ""); // Mixin reads selectors without their spaces: "getMobLooting (L...;)I" is one of a mod
        if (s.startsWith("L")) {
            int semi = s.indexOf(';');
            if (semi > 0) s = s.substring(semi + 1);
        }
        return s;
    }

    private static Object value(AnnotationNode a, String key) {
        if (a.values == null) return null;
        for (int i = 0; i + 1 < a.values.size(); i += 2) if (key.equals(a.values.get(i))) return a.values.get(i + 1);
        return null;
    }
}
