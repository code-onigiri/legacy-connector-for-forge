package dev.modding.legacyconnector.compat.rple;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.LookupSwitchInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TableSwitchInsnNode;

/**
 * Finds the block colors a class registers through RPLE's API by reading its bytecode, without running it: calls of the form
 * {@code registry.colorizeBlock("Mod:block:1").brightness(0xF80).apply()}. RPLE itself is not hosted (it patches the 1.7.10 engine), so its
 * event never fires; the calls of its own default table and of the mods that support it are still in the user's jars.
 * Only constant arguments count; anything computed at run time is reported as unreadable.
 */
final class ColorizerCalls {
    private static final String API = "com/falsepattern/rple/api/common/";
    private static final String REGISTRY = API + "colorizer/RPLEBlockColorRegistry";
    private static final String COLORIZER = API + "colorizer/RPLEBlockColorizer";
    private static final String GREY = API + "color/LightValueColor";
    private static final byte[] CALL = "colorizeBlock".getBytes(StandardCharsets.US_ASCII);

    /** One call chain. The block is named by {@code id}, or held by the static field {@code owner.field} (internal class name). */
    record Call(BlockColors.BlockId id, String owner, String field, int fieldMeta, int brightness, int translucency) {}

    final List<Call> calls = new ArrayList<>();
    int unreadable;

    /** Class bytes by internal name (the jar being read, then RPLE's), or null. */
    private final Function<String, byte[]> classes;
    private final Map<String, Map<String, Integer>> colorFields = new HashMap<>();

    ColorizerCalls(Function<String, byte[]> classes) {
        this.classes = classes;
    }

    /** Cheap test before parsing: names stand as plain bytes in the constant pool. */
    static boolean mentions(byte[] classFile) {
        outer:
        for (int i = 0, end = classFile.length - CALL.length; i <= end; i++) {
            for (int j = 0; j < CALL.length; j++) if (classFile[i + j] != CALL[j]) continue outer;
            return true;
        }
        return false;
    }

    void read(byte[] classFile) {
        ClassNode node = new ClassNode();
        new ClassReader(classFile).accept(node, ClassReader.SKIP_FRAMES | ClassReader.SKIP_DEBUG);
        for (MethodNode m : node.methods) read(m);
    }

    private void read(MethodNode method) {
        Set<LabelNode> targets = null;
        boolean open = false;
        boolean bad = false;
        BlockColors.BlockId id = null;
        FieldInsnNode field = null;
        int fieldMeta = -1;
        int brightness = BlockColors.NONE;
        int translucency = BlockColors.NONE;
        for (AbstractInsnNode insn : method.instructions) {
            if (!(insn instanceof MethodInsnNode call)) continue;
            if (call.owner.equals(REGISTRY) && call.name.equals("colorizeBlock")) {
                if (targets == null) targets = jumpTargets(method);
                if (open) unreadable++; // the block before was handed on to other code
                open = true;
                bad = false;
                id = null;
                field = null;
                fieldMeta = -1;
                brightness = BlockColors.NONE;
                translucency = BlockColors.NONE;
                AbstractInsnNode arg = before(call, targets);
                Type[] types = Type.getArgumentTypes(call.desc);
                if (types.length == 2) {
                    Integer meta = intConstant(arg);
                    if (meta == null || meta < 0) bad = true;
                    else fieldMeta = meta;
                    arg = arg == null ? null : before(arg, targets);
                }
                if (types[0].getDescriptor().equals("Ljava/lang/String;")) {
                    id = arg instanceof LdcInsnNode ldc && ldc.cst instanceof String s ? BlockColors.BlockId.parse(s) : null;
                    if (id == null) bad = true;
                } else if (arg instanceof FieldInsnNode f && f.getOpcode() == Opcodes.GETSTATIC) {
                    field = f;
                } else {
                    bad = true;
                }
            } else if (open && call.owner.equals(COLORIZER)) {
                switch (call.name) {
                    case "brightness" -> {
                        brightness = color(before(call, targets));
                        bad |= brightness == BlockColors.NONE;
                    }
                    case "translucency" -> {
                        translucency = color(before(call, targets));
                        bad |= translucency == BlockColors.NONE;
                    }
                    case "apply" -> {
                        open = false;
                        if (bad) unreadable++;
                        else if (id != null) calls.add(new Call(id, null, null, -1, brightness, translucency));
                        else calls.add(new Call(null, field.owner, field.name, fieldMeta, brightness, translucency));
                    }
                    default -> { }
                }
            }
        }
        if (open) unreadable++;
    }

    private int color(AbstractInsnNode arg) {
        Integer constant = intConstant(arg);
        if (constant != null) return constant >= 0 && constant <= 0xFFF ? constant : BlockColors.NONE;
        if (arg instanceof FieldInsnNode f && f.getOpcode() == Opcodes.GETSTATIC) {
            return colorFields.computeIfAbsent(f.owner, this::readColorFields).getOrDefault(f.name, BlockColors.NONE);
        }
        return BlockColors.NONE;
    }

    /** The named colors a class holds in static fields, {@code static final X NAME = new X(..., 0xRGB)} (its enum constants too). */
    /** The named colors of {@code owner}'s static fields (constant name to {@code 0xRGB}); see {@link #readColorFields}. */
    Map<String, Integer> colorFields(String owner) {
        return colorFields.computeIfAbsent(owner, this::readColorFields);
    }

    private Map<String, Integer> readColorFields(String owner) {
        Map<String, Integer> out = new HashMap<>();
        byte[] bytes = classes.apply(owner);
        if (bytes == null) return out;
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, ClassReader.SKIP_FRAMES | ClassReader.SKIP_DEBUG);
        boolean isEnum = "java/lang/Enum".equals(node.superName);
        for (MethodNode m : node.methods) {
            if (!m.name.equals("<clinit>")) continue;
            Set<LabelNode> targets = jumpTargets(m);
            for (AbstractInsnNode insn : m.instructions) {
                if (insn.getOpcode() != Opcodes.PUTSTATIC || !((FieldInsnNode) insn).owner.equals(owner)) continue;
                if (!(before(insn, targets) instanceof MethodInsnNode init) || !init.name.equals("<init>") || !init.owner.equals(owner)) continue;
                List<Integer> ints = new ArrayList<>(); // the trailing int arguments, last first
                int params = Type.getArgumentTypes(init.desc).length;
                for (AbstractInsnNode a = before(init, targets); ints.size() < params; a = before(a, targets)) {
                    Integer v = intConstant(a);
                    if (v == null) break;
                    ints.add(v);
                }
                int own = ints.size() - (isEnum ? 1 : 0); // an enum constant's first int is its ordinal
                int color = BlockColors.NONE;
                if (own == 1) color = ints.get(0);
                else if (own == 3 && ints.subList(0, 3).stream().allMatch(v -> v >= 0 && v <= 15)) color = ints.get(2) << 8 | ints.get(1) << 4 | ints.get(0);
                else if (own == 0 && isEnum && owner.equals(GREY)) color = ColorConfig.grey(ints.get(0)); // its constants are numbered by light level
                if (color >= 0 && color <= 0xFFF) out.put(((FieldInsnNode) insn).name, color);
            }
        }
        return out;
    }

    private static Set<LabelNode> jumpTargets(MethodNode method) {
        Set<LabelNode> out = new HashSet<>();
        for (AbstractInsnNode insn : method.instructions) {
            if (insn instanceof JumpInsnNode j) {
                out.add(j.label);
            } else if (insn instanceof TableSwitchInsnNode s) {
                out.addAll(s.labels);
                out.add(s.dflt);
            } else if (insn instanceof LookupSwitchInsnNode s) {
                out.addAll(s.labels);
                out.add(s.dflt);
            }
        }
        return out;
    }

    /** The instruction that pushed the value before {@code insn}'s; null where another path may join (a {@code ? :} argument). */
    private static AbstractInsnNode before(AbstractInsnNode insn, Set<LabelNode> jumpTargets) {
        for (AbstractInsnNode p = insn.getPrevious(); p != null; p = p.getPrevious()) {
            if (p instanceof LabelNode label && jumpTargets.contains(label)) return null;
            if (p.getOpcode() >= 0 && p.getOpcode() != Opcodes.I2S && p.getOpcode() != Opcodes.CHECKCAST) return p;
        }
        return null;
    }

    private static Integer intConstant(AbstractInsnNode insn) {
        if (insn == null) return null;
        int op = insn.getOpcode();
        if (op >= Opcodes.ICONST_M1 && op <= Opcodes.ICONST_5) return op - Opcodes.ICONST_0;
        if (op == Opcodes.BIPUSH || op == Opcodes.SIPUSH) return ((IntInsnNode) insn).operand;
        return insn instanceof LdcInsnNode ldc && ldc.cst instanceof Integer i ? i : null;
    }
}
