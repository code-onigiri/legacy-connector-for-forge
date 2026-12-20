package dev.modding.legacyconnector.mixinplugin;

import java.util.ArrayList;
import java.util.List;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.transformer.ClassInfo;

/**
 * Stack map frames that chop locals, written out as full frames before a translated mod's mixins apply to a class, in the target node and in the
 * copy of its frames Mixin keeps.
 *
 * <p>Mixin's local capture (LocalCapture, {@code Locals.getLocalsAt}) shrinks the frame at a CHOP frame by the frame's whole size (at least the
 * method's argument slots) instead of by the number of chopped locals, so every local declared before the chop but still in scope after it went
 * missing: a hook captured after a short loop at the end of a method (Iceberg's tooltip post hook at {@code popPose}, after the image loop of
 * {@code GuiGraphics.renderTooltipInternal}) failed with "LVT has incompatible changes" and was skipped. A full frame names its locals, which
 * Mixin reads correctly. The class gets new frames when it is written anyway, so the rewrite changes nothing else; a native mod's capture keeps
 * working (it takes a leading part of the locals, which only grow back to what the method has).
 */
final class LocalCaptureFrames {
    private LocalCaptureFrames() {}

    /** Rewrites every CHOP frame of the class as the equivalent full frame; returns the methods changed. */
    static List<MethodNode> fullChops(ClassNode owner) {
        List<MethodNode> changed = new ArrayList<>();
        for (MethodNode method : owner.methods) {
            if (method.instructions == null || method.instructions.size() == 0) continue;
            if (fullChops(owner.name, method)) changed.add(method);
        }
        return changed;
    }

    static boolean fullChops(String owner, MethodNode method) {
        List<Object> locals = initialLocals(owner, method);
        boolean changed = false;
        for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (!(insn instanceof FrameNode frame)) continue;
            switch (frame.type) {
                case Opcodes.F_NEW, Opcodes.F_FULL -> locals = new ArrayList<>(frame.local == null ? List.of() : frame.local);
                case Opcodes.F_APPEND -> locals.addAll(frame.local);
                case Opcodes.F_CHOP -> {
                    int chopped = frame.local == null ? 0 : frame.local.size();
                    for (int i = 0; i < chopped && !locals.isEmpty(); i++) locals.remove(locals.size() - 1);
                    FrameNode full = new FrameNode(Opcodes.F_FULL, locals.size(), locals.toArray(), 0, new Object[0]);
                    method.instructions.set(frame, full);
                    insn = full;
                    changed = true;
                }
                default -> {
                    // F_SAME, F_SAME1: the locals stay as they are
                }
            }
        }
        return changed;
    }

    /** The frame a method starts with: {@code this} (unless static) and its parameters, one entry per variable as frames list them. */
    static List<Object> initialLocals(String owner, MethodNode method) {
        List<Object> locals = new ArrayList<>();
        if ((method.access & Opcodes.ACC_STATIC) == 0) locals.add("<init>".equals(method.name) ? Opcodes.UNINITIALIZED_THIS : owner);
        for (Type t : Type.getArgumentTypes(method.desc)) {
            switch (t.getSort()) {
                case Type.BOOLEAN, Type.CHAR, Type.BYTE, Type.SHORT, Type.INT -> locals.add(Opcodes.INTEGER);
                case Type.FLOAT -> locals.add(Opcodes.FLOAT);
                case Type.LONG -> locals.add(Opcodes.LONG);
                case Type.DOUBLE -> locals.add(Opcodes.DOUBLE);
                case Type.ARRAY -> locals.add(t.getDescriptor());
                default -> locals.add(t.getInternalName());
            }
        }
        return locals;
    }

    /**
     * Mixin keeps a copy of each method's frames in the class's {@link ClassInfo}, read from the class as compiled (with its CHOP frames), and
     * prefers it to the frames of the node it transforms (expanded frames, as ModLauncher reads it, or the full frames of {@link #fullChops}).
     * Every method whose kept frames chop is re-read from the node; returns how many.
     */
    static int refreshChops(ClassInfo info, ClassNode owner) throws ReflectiveOperationException {
        java.lang.reflect.Field frames = ClassInfo.Method.class.getDeclaredField("frames");
        frames.setAccessible(true);
        java.lang.reflect.Method gather = ClassInfo.Method.class.getDeclaredMethod("gatherFrames", MethodNode.class);
        gather.setAccessible(true);
        int refreshed = 0;
        for (MethodNode method : owner.methods) {
            if (method.instructions == null || method.instructions.size() == 0) continue;
            ClassInfo.Method record = info.findMethod(method, ClassInfo.INCLUDE_ALL);
            if (record == null) continue;
            @SuppressWarnings("unchecked")
            List<Object> kept = (List<Object>) frames.get(record);
            boolean chops = false;
            for (Object frame : kept) if (frame instanceof ClassInfo.FrameData data && data.type == Opcodes.F_CHOP) chops = true;
            if (!chops) continue;
            List<?> fresh = (List<?>) gather.invoke(record, method);
            kept.clear();
            kept.addAll(fresh);
            refreshed++;
        }
        return refreshed;
    }
}
