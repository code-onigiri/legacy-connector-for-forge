package dev.modding.legacyconnector.loader.transform.compat;

import dev.modding.legacyconnector.loader.LegacyVersion;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

/** IC2 Experimental 2.2.828 creates a second compound but writes steam into the condensate compound again. */
public final class Ic2SteamTanks {
    private Ic2SteamTanks() {}

    public static void apply(ClassNode node, LegacyVersion version) {
        if (version != LegacyVersion.V1_7_10 || !node.name.equals("ic2/core/block/kineticgenerator/tileentity/TileEntitySteamKineticGenerator")) return;
        for (var method : node.methods) {
            if (!method.name.equals("writeToNBT")) continue;
            var code = java.util.Arrays.stream(method.instructions.toArray()).filter(i -> i.getOpcode() >= 0).toArray();
            for (int i = 2; i + 6 < code.length; i++) {
                if (code[i] instanceof FieldInsnNode tank && tank.getOpcode() == Opcodes.GETFIELD && tank.name.equals("SteamTank")
                        && code[i - 2] instanceof VarInsnNode target && target.getOpcode() == Opcodes.ASTORE
                        && code[i + 1] instanceof VarInsnNode arg && arg.getOpcode() == Opcodes.ALOAD && arg.var != target.var
                        && code[i + 2] instanceof MethodInsnNode write && write.name.equals("writeToNBT")
                        && code[i + 5] instanceof LdcInsnNode key && "SteamTank".equals(key.cst)
                        && code[i + 6] instanceof VarInsnNode value && value.getOpcode() == Opcodes.ALOAD && value.var == target.var) {
                    arg.var = target.var;
                    return;
                }
            }
        }
    }
}
