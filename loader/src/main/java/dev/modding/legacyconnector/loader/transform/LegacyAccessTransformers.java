package dev.modding.legacyconnector.loader.transform;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipFile;
import dev.modding.legacyconnector.loader.LegacyJar;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Legacy access transformers ({@code FMLAT: x_at.cfg} in a jar's manifest) aimed at other mods' classes. FML applied every jar's
 * transformer to every class it loaded, so an add-on could open its parent mod's members (Alfheim widens dozens of Botania fields and
 * methods; its QuartzExtender reads BlockSpecialQuartz's private iconNames). Entries for Minecraft, FML and Forge classes are left to the
 * shim, whose members are already public. As FML: access is only widened, never narrowed; {@code -f}/{@code +f} remove or add final;
 * {@code *} is every field and {@code *()} every method of the class; a private method made accessible is called with invokevirtual
 * inside its class.
 */
public final class LegacyAccessTransformers {
    private static final Logger LOG = LoggerFactory.getLogger("Legacy Connector");

    private record Entry(int access, int finalChange, String member, String desc) {}

    private final Map<String, List<Entry>> byClass;

    private LegacyAccessTransformers(Map<String, List<Entry>> byClass) {
        this.byClass = byClass;
    }

    public static LegacyAccessTransformers of(List<LegacyJar> jars) {
        Map<String, List<Entry>> byClass = new HashMap<>();
        for (LegacyJar jar : jars) {
            if (jar.accessTransformer == null || jar.accessTransformer.isBlank()) continue;
            try (ZipFile zip = new ZipFile(jar.path.toFile())) {
                for (String file : jar.accessTransformer.trim().split("[\\s,]+")) {
                    var entry = zip.getEntry("META-INF/" + file);
                    if (entry == null) continue;
                    String text = new String(zip.getInputStream(entry).readAllBytes(), StandardCharsets.UTF_8);
                    for (String line : text.split("\\R")) parse(line, byClass);
                }
            } catch (IOException | RuntimeException e) {
                LOG.debug("Legacy Connector: access transformer of {} unreadable: {}", jar.fileName(), e.toString());
            }
        }
        return new LegacyAccessTransformers(byClass);
    }

    private static void parse(String line, Map<String, List<Entry>> byClass) {
        int hash = line.indexOf('#');
        if (hash >= 0) line = line.substring(0, hash);
        String[] parts = line.trim().split("\\s+");
        if (parts.length < 2 || parts[0].isEmpty()) return;
        String mod = parts[0];
        int finalChange = mod.endsWith("-f") ? -1 : mod.endsWith("+f") ? 1 : 0;
        if (finalChange != 0) mod = mod.substring(0, mod.length() - 2);
        int access = switch (mod) {
            case "public" -> Opcodes.ACC_PUBLIC;
            case "protected" -> Opcodes.ACC_PROTECTED;
            case "private" -> Opcodes.ACC_PRIVATE;
            case "default" -> 0;
            default -> -1;
        };
        if (access < 0) return;
        String owner = parts[1].replace('.', '/');
        // the shim's own classes are public throughout; only mod classes need the legacy transformer
        if (owner.startsWith("net/minecraft/") || owner.startsWith("cpw/mods/") || owner.startsWith("net/minecraftforge/")) return;
        String member = null;
        String desc = null;
        if (parts.length > 2) {
            member = parts[2];
            int paren = member.indexOf('(');
            if (paren >= 0) {
                desc = member.substring(paren);
                member = member.substring(0, paren);
            }
        }
        byClass.computeIfAbsent(owner, k -> new ArrayList<>()).add(new Entry(access, finalChange, member, desc));
    }

    public boolean isEmpty() {
        return byClass.isEmpty();
    }

    /** The class with its access widened by the entries naming it, or {@code bytes} itself when none do. */
    public byte[] apply(String internalName, byte[] bytes) {
        List<Entry> entries = byClass.get(internalName);
        if (entries == null || bytes == null) return bytes;
        try {
            ClassNode node = new ClassNode();
            new ClassReader(bytes).accept(node, 0);
            boolean changed = false;
            List<MethodNode> opened = new ArrayList<>();
            for (Entry e : entries) {
                if (e.member == null) {
                    int access = fixed(node.access, e);
                    if (access != node.access) {
                        node.access = access;
                        changed = true;
                    }
                    continue;
                }
                if (e.desc == null) {
                    for (FieldNode f : node.fields) {
                        if (!e.member.equals("*") && !e.member.equals(f.name)) continue;
                        int access = fixed(f.access, e);
                        if (access != f.access) {
                            f.access = access;
                            changed = true;
                        }
                    }
                } else {
                    for (MethodNode m : node.methods) {
                        boolean all = e.member.equals("*") && e.desc.equals("()");
                        if (!all && !(e.member.equals(m.name) && e.desc.equals(m.desc))) continue;
                        int access = fixed(m.access, e);
                        if (access != m.access) {
                            if ((m.access & Opcodes.ACC_PRIVATE) != 0 && (access & Opcodes.ACC_PRIVATE) == 0 && !m.name.equals("<init>")) opened.add(m);
                            m.access = access;
                            changed = true;
                        }
                    }
                }
            }
            if (!changed) return bytes;
            if (!opened.isEmpty()) {
                // a private method was called with invokespecial; once it is not private that would skip overrides (FML did the same rewrite)
                for (MethodNode m : node.methods) {
                    for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                        if (insn instanceof MethodInsnNode call && call.getOpcode() == Opcodes.INVOKESPECIAL && call.owner.equals(node.name)) {
                            for (MethodNode o : opened) {
                                if (o.name.equals(call.name) && o.desc.equals(call.desc) && (o.access & Opcodes.ACC_STATIC) == 0) call.setOpcode(Opcodes.INVOKEVIRTUAL);
                            }
                        }
                    }
                }
            }
            ClassWriter writer = new ClassWriter(0);
            node.accept(writer);
            return writer.toByteArray();
        } catch (RuntimeException ex) {
            return bytes;
        }
    }

    /** FML 1.7.10's AccessTransformer.getFixedAccess: the new access is the wider of the old and the target; final as asked. */
    private static int fixed(int access, Entry e) {
        int ret = access & ~(Opcodes.ACC_PUBLIC | Opcodes.ACC_PROTECTED | Opcodes.ACC_PRIVATE);
        int old = access & (Opcodes.ACC_PUBLIC | Opcodes.ACC_PROTECTED | Opcodes.ACC_PRIVATE);
        ret |= switch (e.access) {
            case Opcodes.ACC_PRIVATE -> old;
            case 0 -> old == Opcodes.ACC_PRIVATE ? 0 : old;
            case Opcodes.ACC_PROTECTED -> old == Opcodes.ACC_PUBLIC ? Opcodes.ACC_PUBLIC : Opcodes.ACC_PROTECTED;
            default -> Opcodes.ACC_PUBLIC;
        };
        if (e.finalChange < 0) ret &= ~Opcodes.ACC_FINAL;
        else if (e.finalChange > 0) ret |= Opcodes.ACC_FINAL;
        return ret;
    }
}
