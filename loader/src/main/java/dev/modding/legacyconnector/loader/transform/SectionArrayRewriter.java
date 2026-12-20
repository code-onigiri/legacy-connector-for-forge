package dev.modding.legacyconnector.loader.transform;

import dev.modding.legacyconnector.loader.LegacyVersion;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.BasicInterpreter;
import org.objectweb.asm.tree.analysis.BasicValue;
import org.objectweb.asm.tree.analysis.Frame;

/**
 * A 1.7.10 chunk keeps its blocks in sixteen sections ({@code Chunk.getBlockStorageArray()}, heights 0-255), and mod code indexes that array with
 * {@code y >> 4}. A modern world reaches below 0 and above 255 (the overworld: -64..319), and the floor clamps of such code are moved to the world's
 * floor ({@link WorldFloorClampRewriter}), so the same code computes the index -1 or 16 for a block it places there: an
 * {@code ArrayIndexOutOfBoundsException} (MineFactory Reloaded's rubber tree grown at y below 0 crashed the block use).
 *
 * <p>Rule. Every {@code aaload} and {@code aastore} on an array of chunk sections (found by data flow: the array value's type is
 * {@code ExtendedBlockStorage[]}) becomes a call of the section class's {@code mcc$sectionAt} / {@code mcc$storeSectionAt}. Inside 0-15 they behave
 * as the array access; outside they reach the chunk's sections at those heights, or are a missing section where the world has none.</p>
 */
public final class SectionArrayRewriter {
    private SectionArrayRewriter() {}

    private static final String SECTION_SUFFIX = "net/minecraft/world/chunk/storage/ExtendedBlockStorage";

    /** Number of array accesses rewritten in the class. */
    public static int apply(ClassNode node, LegacyVersion version) {
        if (version.family() != LegacyVersion.V1_7_10) return 0;
        int changed = 0;
        for (MethodNode m : node.methods) {
            if (m.instructions == null || m.instructions.size() == 0 || !mentionsSections(m)) continue;
            Frame<BasicValue>[] frames;
            try {
                frames = new Analyzer<>(new SectionInterpreter()).analyze(node.name, m);
            } catch (AnalyzerException | RuntimeException e) {
                continue;
            }
            AbstractInsnNode[] insns = m.instructions.toArray();
            for (int i = 0; i < insns.length; i++) {
                AbstractInsnNode in = insns[i];
                Frame<BasicValue> f = frames[i];
                if (f == null) continue;
                int op = in.getOpcode();
                BasicValue array;
                if (op == Opcodes.AALOAD && f.getStackSize() >= 2) array = f.getStack(f.getStackSize() - 2);
                else if (op == Opcodes.AASTORE && f.getStackSize() >= 3) array = f.getStack(f.getStackSize() - 3);
                else continue;
                String element = sectionElement(array);
                if (element == null) continue;
                String desc = op == Opcodes.AALOAD ? "([L" + element + ";I)L" + element + ";" : "([L" + element + ";IL" + element + ";)V";
                String name = op == Opcodes.AALOAD ? "mcc$sectionAt" : "mcc$storeSectionAt";
                m.instructions.set(in, new MethodInsnNode(Opcodes.INVOKESTATIC, element, name, desc, false));
                changed++;
            }
        }
        return changed;
    }

    private static boolean mentionsSections(MethodNode m) {
        for (AbstractInsnNode i = m.instructions.getFirst(); i != null; i = i.getNext()) {
            if (i instanceof MethodInsnNode mi && mi.desc.contains(SECTION_SUFFIX + ";")) return true;
            if (i instanceof org.objectweb.asm.tree.FieldInsnNode fi && fi.desc.contains(SECTION_SUFFIX + ";")) return true;
        }
        return m.desc.contains(SECTION_SUFFIX + ";") || (m.localVariables != null && m.localVariables.stream().anyMatch(l -> l.desc.contains(SECTION_SUFFIX)));
    }

    /** The element class of a section array value, or null. */
    private static String sectionElement(BasicValue v) {
        if (v == null || v.getType() == null || v.getType().getSort() != Type.ARRAY || v.getType().getDimensions() != 1) return null;
        Type e = v.getType().getElementType();
        return e.getSort() == Type.OBJECT && e.getInternalName().endsWith(SECTION_SUFFIX) ? e.getInternalName() : null;
    }

    /** {@link BasicInterpreter} that keeps the exact type of section arrays (everything else as usual). */
    private static final class SectionInterpreter extends BasicInterpreter {
        SectionInterpreter() {
            super(Opcodes.ASM9);
        }

        @Override
        public BasicValue newValue(Type type) {
            if (type != null && type.getSort() == Type.ARRAY && type.getDimensions() == 1 && type.getElementType().getSort() == Type.OBJECT
                    && type.getElementType().getInternalName().endsWith(SECTION_SUFFIX)) return new BasicValue(type);
            return super.newValue(type);
        }

        @Override
        public BasicValue merge(BasicValue a, BasicValue b) {
            if (a.equals(b)) return a;
            // a section array merged with null (or another reference) is a plain reference: not rewritten
            if (a.isReference() && b.isReference()) return BasicValue.REFERENCE_VALUE;
            return super.merge(a, b);
        }
    }
}
