package dev.modding.legacyconnector.loader.transform;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Finds the places where a legacy coremod makes the game construct a subclass from a mod instead of one of Minecraft's classes (Galacticraft's
 * {@code GCEntityPlayerMP} / {@code GCEntityClientPlayerMP} for {@code EntityPlayerMP} / {@code EntityPlayerSP}). Three forms are read from the same
 * before/after comparison as the hooks:
 * <ul>
 * <li>{@code new}: a method that constructed a Minecraft class constructs a class outside Minecraft now ({@code NEW} and {@code INVOKESPECIAL <init>} of the
 * same descriptor swapped; a replaced factory method body ends up in this form too);</li>
 * <li>{@code super}: a Minecraft class got a superclass outside Minecraft (the mod class in between).</li>
 * </ul>
 * The list is written for the run time ({@code coremod-swaps-<mc>.txt}, one {@code kind TAB minecraft class TAB mod class TAB site TAB constructor descriptor}
 * per line, SRG names), which makes the legacy view of the game's object an instance of the mod's class and forwards the overridden methods.
 */
public final class CoremodClassSwaps {
    private static final Logger LOG = LoggerFactory.getLogger("Legacy Connector");

    private CoremodClassSwaps() {}

    /** One swap: the Minecraft class, what replaces it, where the transformer did it ({@code Class.method+desc}; the class for {@code super}), and the constructor descriptor. */
    public record Swap(String kind, String vanilla, String mod, String site, String ctorDesc) {
        @Override
        public String toString() {
            return kind + "\t" + vanilla + "\t" + mod + "\t" + site + "\t" + ctorDesc;
        }
    }

    private static boolean minecraft(String internal) {
        return internal.startsWith("net/minecraft/") || internal.startsWith("com/mojang/");
    }

    /** The swaps of one class: {@code after} against {@code before}. */
    public static List<Swap> find(ClassNode before, ClassNode after) {
        List<Swap> out = new ArrayList<>();
        if (after.superName != null && before.superName != null && !after.superName.equals(before.superName)
                && minecraft(before.superName) && !minecraft(after.superName) && !after.superName.startsWith("java/")) {
            out.add(new Swap("super", before.name, after.superName, before.name, ""));
        }
        Map<String, MethodNode> old = new LinkedHashMap<>();
        for (MethodNode m : before.methods) old.put(m.name + m.desc, m);
        for (MethodNode now : after.methods) {
            MethodNode was = old.get(now.name + now.desc);
            if (was == null) continue;
            List<MethodInsnNode> removed = constructors(was);
            List<MethodInsnNode> added = constructors(now);
            for (MethodInsnNode gone : removed) {
                if (!minecraft(gone.owner)) continue;
                boolean stillThere = added.stream().anyMatch(a -> a.owner.equals(gone.owner) && a.desc.equals(gone.desc)) && count(added, gone) >= count(removed, gone);
                if (stillThere) continue;
                for (MethodInsnNode now2 : added) {
                    if (minecraft(now2.owner) || now2.owner.startsWith("java/") || !now2.desc.equals(gone.desc)) continue;
                    if (removed.stream().anyMatch(r -> r.owner.equals(now2.owner))) continue;
                    if (!newOf(now, now2.owner) || !newOf(was, gone.owner)) continue;
                    Swap swap = new Swap("new", gone.owner, now2.owner, before.name + "." + now.name + now.desc, gone.desc);
                    if (out.stream().noneMatch(s -> s.vanilla.equals(swap.vanilla) && s.mod.equals(swap.mod) && s.site.equals(swap.site))) out.add(swap);
                    break;
                }
            }
        }
        return out;
    }

    private static int count(List<MethodInsnNode> list, MethodInsnNode like) {
        return (int) list.stream().filter(a -> a.owner.equals(like.owner) && a.desc.equals(like.desc)).count();
    }

    /** The {@code INVOKESPECIAL <init>} calls of a method. */
    private static List<MethodInsnNode> constructors(MethodNode m) {
        List<MethodInsnNode> out = new ArrayList<>();
        for (AbstractInsnNode insn : m.instructions) {
            if (insn instanceof MethodInsnNode call && call.getOpcode() == org.objectweb.asm.Opcodes.INVOKESPECIAL && call.name.equals("<init>")) out.add(call);
        }
        return out;
    }

    private static boolean newOf(MethodNode m, String type) {
        for (AbstractInsnNode insn : m.instructions) {
            if (insn instanceof TypeInsnNode t && t.getOpcode() == org.objectweb.asm.Opcodes.NEW && t.desc.equals(type)) return true;
        }
        return false;
    }

    /** The swaps of every change, each once. */
    public static List<Swap> swaps(List<CoremodHookScan.Change> changes) {
        Map<String, Swap> out = new LinkedHashMap<>();
        for (CoremodHookScan.Change c : changes) {
            try {
                for (Swap s : find(c.before(), c.after())) out.putIfAbsent(s.toString(), s);
            } catch (RuntimeException e) {
                LOG.debug("Legacy Connector: the class swaps of {} in {} could not be read", c.transformer(), c.className(), e);
            }
        }
        return new ArrayList<>(out.values());
    }

    /** Writes the list ({@code coremod-swaps-<mc>.txt} next to the hook list); an empty list removes the file. */
    static void write(List<CoremodHookScan.Change> changes, Path file, String mc) throws IOException {
        List<Swap> swaps = swaps(changes);
        if (swaps.isEmpty()) {
            Files.deleteIfExists(file);
            return;
        }
        StringBuilder text = new StringBuilder();
        for (Swap s : swaps) text.append(s).append('\n');
        Files.createDirectories(file.getParent());
        Files.writeString(file, text, StandardCharsets.UTF_8);
        LOG.info("Legacy Connector: legacy coremods make Minecraft {} construct {} (listed in {}; the run time gives the game's objects the mod's class and forwards the methods it overrides)",
                mc, swaps.stream().map(s -> s.vanilla().substring(s.vanilla().lastIndexOf('/') + 1) + " as " + s.mod().substring(s.mod().lastIndexOf('/') + 1)).distinct().toList(), file.getFileName());
    }
}
