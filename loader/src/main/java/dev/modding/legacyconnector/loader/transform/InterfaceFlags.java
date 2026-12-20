package dev.modding.legacyconnector.loader.transform;

import dev.modding.legacyconnector.loader.shim.ClassInfo;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Makes the "owner is an interface" flag of every method call and method handle agree with the owner class.
 * Java 8's JVM tolerated a plain method reference to an interface's method (some toolchains, such as Retrolambda or
 * old ECJ, emit them, FiskHeroes' lambdas in interface default methods among them); Java 9 and later reject the
 * class with "Inconsistent constant pool data ... is CONSTANT_MethodRef and should be CONSTANT_InterfaceMethodRef".
 */
public final class InterfaceFlags {
    private InterfaceFlags() {}

    /** @return the number of call sites and handles that were corrected */
    public static int apply(ClassNode node, Hierarchy h) {
        return apply(node, owner -> interfaceOwner(owner, h));
    }

    /**
     * The same with another source of class kinds: {@code kind} answers whether a class is an interface, or null when it does not know the class
     * exactly (its call sites then stay as they are).
     */
    public static int apply(ClassNode node, java.util.function.Function<String, Boolean> kind) {
        int fixed = 0;
        for (MethodNode method : node.methods) {
            if (method.instructions == null) continue;
            for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof MethodInsnNode m) {
                    if (m.owner.startsWith("[")) continue;
                    Boolean itf = kind.apply(m.owner);
                    if (itf == null && m.getOpcode() == Opcodes.INVOKEINTERFACE) itf = Boolean.TRUE; // unknown owner: keep it an interface call
                    if (itf != null && m.itf != itf) {
                        m.itf = itf;
                        // A call written against a class that the shim models as an interface (1.6.4's NetHandler is 1.7.10's INetHandler) or the other way round
                        if (itf && m.getOpcode() == Opcodes.INVOKEVIRTUAL) m.setOpcode(Opcodes.INVOKEINTERFACE);
                        else if (!itf && m.getOpcode() == Opcodes.INVOKEINTERFACE) m.setOpcode(Opcodes.INVOKEVIRTUAL);
                        fixed++;
                    }
                } else if (insn instanceof InvokeDynamicInsnNode d) {
                    Handle bsm = fix(d.bsm, kind);
                    if (bsm != d.bsm) {
                        d.bsm = bsm;
                        fixed++;
                    }
                    for (int i = 0; i < d.bsmArgs.length; i++) {
                        if (d.bsmArgs[i] instanceof Handle handle) {
                            Handle f = fix(handle, kind);
                            if (f != handle) {
                                d.bsmArgs[i] = f;
                                fixed++;
                            }
                        }
                    }
                }
            }
        }
        return fixed;
    }

    private static Handle fix(Handle handle, java.util.function.Function<String, Boolean> kind) {
        if (handle.getTag() < Opcodes.H_INVOKEVIRTUAL) return handle; // field handles
        Boolean itf = kind.apply(handle.getOwner());
        if (itf == null && handle.getTag() == Opcodes.H_INVOKEINTERFACE) itf = Boolean.TRUE;
        if (itf == null || itf == handle.isInterface()) return handle;
        int tag = handle.getTag();
        if (itf && tag == Opcodes.H_INVOKEVIRTUAL) tag = Opcodes.H_INVOKEINTERFACE;
        else if (!itf && tag == Opcodes.H_INVOKEINTERFACE) tag = Opcodes.H_INVOKEVIRTUAL;
        return new Handle(tag, handle.getOwner(), handle.getName(), handle.getDesc(), itf);
    }

    /** Null when the class is not known (an absent dependency): its call sites stay as they are. */
    private static Boolean interfaceOwner(String owner, Hierarchy h) {
        ClassInfo info = h.find(owner);
        if (info == null) return null;
        return (info.access & Opcodes.ACC_INTERFACE) != 0;
    }
}
