package dev.modding.legacyconnector.loader.transform;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.util.Textifier;

/**
 * ASM's Textifier as legacy mods knew it (ASM 5, which Forge 1.7.10 and 1.12.2 shipped). ASM 6+ prints a call to an interface method with an
 * extra {@code " (itf)"} and long, float and double constants with a type suffix ({@code LDC 0.5D}); coremods that hash or compare the printed
 * text of another mod's method to find out whether they know its version (Logistics Pipes against Thermal Dynamics) saw a different text and
 * refused to load. Coremod classes' references to {@code org.objectweb.asm.util.Textifier} point here (LegacyCoreModTransformers.modernizeApi); every other
 * line prints as ASM 9 does, which is the same as ASM 5 for code a legacy class file holds.
 */
public class CompatTextifier extends Textifier {
    public CompatTextifier() {
        super(Opcodes.ASM9);
    }

    protected CompatTextifier(int api) {
        super(api);
    }

    @Override
    protected Textifier createTextifier() {
        return new CompatTextifier();
    }

    @Override
    public void visitMethodInsn(int opcode, String owner, String name, String descriptor, boolean isInterface) {
        int before = text.size();
        super.visitMethodInsn(opcode, owner, name, descriptor, isInterface);
        if (!isInterface || text.size() != before + 1) return;
        if (text.get(before) instanceof String line && line.endsWith(" (itf)\n")) text.set(before, line.substring(0, line.length() - 7) + "\n");
    }

    @Override
    public void visitLdcInsn(Object value) {
        if (value instanceof Double || value instanceof Float || value instanceof Long) {
            stringBuilder.setLength(0);
            stringBuilder.append(tab2).append("LDC ").append(value).append('\n');
            text.add(stringBuilder.toString());
            return;
        }
        super.visitLdcInsn(value);
    }
}
