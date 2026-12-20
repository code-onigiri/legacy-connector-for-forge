package dev.modding.legacyconnector.loader.transform;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.LookupSwitchInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TableSwitchInsnNode;
import org.objectweb.asm.tree.TryCatchBlockNode;
import org.objectweb.asm.tree.TypeInsnNode;

/**
 * Mods called client helpers from code that runs on both sides (a projectile's {@code onUpdate} spawning its trail through
 * {@code Minecraft.getMinecraft().theWorld}). That worked in single player, where the integrated server shares the JVM with the client,
 * and crashed a dedicated server. A {@code void} method that reaches a client class on every path from its start to its end can never
 * finish on a dedicated server, so it returns at once there; the client runs it unchanged. Methods that touch the client on some
 * paths only (an {@code isRemote} branch) are left alone: their server path still runs.
 */
final class ClientOnlyMethodGuard {
    private static final String GUARD = "dev/modding/legacyconnector/compat/jdk/SideGuard";

    private ClientOnlyMethodGuard() {}

    /** Number of methods given the dedicated-server return. */
    static int apply(ClassNode node, String linkPrefix) {
        String[] client = {linkPrefix + "net/minecraft/client/", linkPrefix + "cpw/mods/fml/client/", linkPrefix + "net/minecraftforge/fml/client/",
                "net/minecraft/client/", "com/mojang/blaze3d/"};
        if (node.invisibleAnnotations != null && node.invisibleAnnotations.stream().anyMatch(a -> a.desc.equals("Lorg/spongepowered/asm/mixin/Mixin;"))) return 0;
        int n = 0;
        for (MethodNode m : node.methods) {
            if (!m.desc.endsWith(")V") || m.name.startsWith("<") || (m.access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE)) != 0) continue;
            if (m.instructions.size() == 0) continue;
            if (alwaysTouchesClient(m, client)) {
                if (lifecycleHandler(m)) {
                    // an FML init handler does common work before it reaches the client (Thaumic Exploration's load registers wand rods, then
                    // its renderers): it must run on a dedicated server up to the first client use, never be dropped whole
                    guardBeforeClientUse(node, m, client);
                } else {
                    guard(node, m);
                }
                n++;
            } else if (guardClientEntries(node, m, linkPrefix)) {
                n++;
            }
        }
        return n;
    }

    private static final String SKIP = GUARD + "$ServerSkip";

    /** A method that takes an FML lifecycle event (FMLPreInitializationEvent, FMLInitializationEvent, ...). */
    static boolean lifecycleHandler(MethodNode m) {
        return m.desc.matches("\\(L[^;]*/fml/common/event/FML(PreInitialization|Initialization|PostInitialization|LoadComplete|ServerAboutToStart|ServerStarting|ServerStarted)Event;\\)V");
    }

    /** Before each instruction that reaches a client class: the call that ends the method on a dedicated server (as for {@code Minecraft.getMinecraft()}). */
    private static void guardBeforeClientUse(ClassNode owner, MethodNode m, String[] client) {
        List<AbstractInsnNode> uses = new ArrayList<>();
        for (AbstractInsnNode insn : m.instructions) if (touchesClient(insn, client)) uses.add(insn);
        wrapSkip(owner, m, uses);
    }

    /**
     * A {@code void} method that reaches the client on some paths only, through {@code Minecraft.getMinecraft()} or
     * {@code FMLClientHandler.instance()} (QuiverBow's particle helper checks its arguments first): on a dedicated server the method
     * returns where it would ask for the client (1.7.10 crashed the server there); what it did before still happens. Returns whether
     * the method had such a call.
     */
    private static boolean guardClientEntries(ClassNode owner, MethodNode m, String linkPrefix) {
        List<MethodInsnNode> entries = new ArrayList<>();
        for (AbstractInsnNode insn : m.instructions) {
            if (!(insn instanceof MethodInsnNode mi) || mi.getOpcode() != Opcodes.INVOKESTATIC || !mi.owner.startsWith(linkPrefix)) continue;
            String o = mi.owner.substring(linkPrefix.length());
            if ((o.equals("net/minecraft/client/Minecraft") && mi.name.equals("getMinecraft"))
                    || (o.endsWith("fml/client/FMLClientHandler") && mi.name.equals("instance"))) entries.add(mi);
        }
        if (entries.isEmpty()) return false;
        wrapSkip(owner, m, new ArrayList<AbstractInsnNode>(entries));
        return true;
    }

    private static void wrapSkip(ClassNode owner, MethodNode m, List<AbstractInsnNode> points) {
        for (AbstractInsnNode mi : points) m.instructions.insertBefore(mi, new MethodInsnNode(Opcodes.INVOKESTATIC, GUARD, "clientOnly", "()V", false));
        LabelNode start = new LabelNode(), end = new LabelNode(), handler = new LabelNode();
        boolean frames = (owner.version & 0xFFFF) >= Opcodes.V1_7;
        for (AbstractInsnNode i = m.instructions.getFirst(); i != null && !frames; i = i.getNext()) frames = i instanceof FrameNode;
        m.instructions.insert(start);
        m.instructions.add(end);
        m.instructions.add(handler);
        // the handler needs no local: every state of the method fits an empty frame
        if (frames) m.instructions.add(new FrameNode(Opcodes.F_FULL, 0, new Object[0], 1, new Object[] {SKIP}));
        m.instructions.add(new InsnNode(Opcodes.POP));
        m.instructions.add(new InsnNode(Opcodes.RETURN));
        m.tryCatchBlocks.add(new TryCatchBlockNode(start, end, handler, SKIP));
        m.maxStack = Math.max(m.maxStack, 1);
    }

    /**
     * Classes of a client package that the real dedicated server had too, plain data the shim's copy loads on a server: common code builds
     * them on both sides (a mod's own registry entries that carry their item model location are registered with one each). Reaching them
     * is no client use; taking them for one made the whole registration method return on a dedicated server, its registry stayed empty.
     */
    private static final String[] SERVER_SHIPPED = {"net/minecraft/client/renderer/block/model/ModelResourceLocation",
            // 1.7.10's icon registrar: the shim's interface loads on a server, where the layer runs a block's or item's registerIcons
            // against a detached atlas to fill the icon arrays its subtype listing counts (SideOnlyStripper keeps such registrars).
            // Guarded, the registrar returned at once there and the arrays stayed null: the server listed fewer subtypes than its
            // clients (Caveworld's ores and gems, metadata 0 only).
            "net/minecraft/client/renderer/texture/IIconRegister",
            // FML 1.2.5-1.7.10's renderer registry was part of the universal jar a dedicated server ran: mods registered their block render
            // handlers in common init code (a 1.6.4 storage mod's load, before its tick handlers, items and API stacks), and on the
            // server that only filled a map. The shim's copy is the same (entity renderers return on a server). Taken for a client use,
            // the init handler returned there on a dedicated server and everything after it was lost.
            "cpw/mods/fml/client/registry/RenderingRegistry"};

    static boolean isClient(String owner, String[] client) {
        if (owner == null) return false;
        if (owner.startsWith("[")) owner = owner.replaceAll("^\\[+L?", "").replace(";", "");
        for (String s : SERVER_SHIPPED) if (owner.equals(s) || owner.endsWith("/" + s)) return false;
        for (String p : client) if (owner.startsWith(p)) return true;
        return false;
    }

    static boolean touchesClient(AbstractInsnNode insn, String[] client) {
        if (insn instanceof MethodInsnNode mi) {
            // the render id counter is plain bookkeeping the dedicated server's FML had (mods read it in common init code, Thaumic Exploration's load)
            if (mi.name.equals("getNextAvailableRenderId") && mi.owner.endsWith("fml/client/registry/RenderingRegistry")) return false;
            return isClient(mi.owner, client);
        }
        if (insn instanceof FieldInsnNode fi) return isClient(fi.owner, client);
        if (insn instanceof TypeInsnNode ti) return isClient(ti.desc, client);
        if (insn instanceof LdcInsnNode ldc && ldc.cst instanceof org.objectweb.asm.Type t && t.getSort() == org.objectweb.asm.Type.OBJECT) return isClient(t.getInternalName(), client);
        return false;
    }

    /** True when no path from the method's start reaches a return or a throw without passing a client reference first. */
    static boolean alwaysTouchesClient(MethodNode m, String[] client) {
        InsnList insns = m.instructions;
        Set<AbstractInsnNode> seen = new HashSet<>();
        ArrayDeque<AbstractInsnNode> work = new ArrayDeque<>();
        boolean anyClient = false;
        work.add(insns.getFirst());
        while (!work.isEmpty()) {
            AbstractInsnNode insn = work.poll();
            if (insn == null || !seen.add(insn)) continue;
            // a handler of a block this instruction is in can be entered from here
            for (TryCatchBlockNode tcb : m.tryCatchBlocks) {
                if (insns.indexOf(tcb.start) <= insns.indexOf(insn) && insns.indexOf(insn) < insns.indexOf(tcb.end)) work.add(tcb.handler);
            }
            if (touchesClient(insn, client)) {
                anyClient = true;
                continue; // this path reached the client
            }
            int op = insn.getOpcode();
            if ((op >= Opcodes.IRETURN && op <= Opcodes.RETURN) || op == Opcodes.ATHROW) return false;
            if (insn instanceof JumpInsnNode j) {
                work.add(j.label);
                if (op == Opcodes.GOTO) continue;
                if (op == Opcodes.JSR) return false;
            } else if (insn instanceof TableSwitchInsnNode ts) {
                work.add(ts.dflt);
                work.addAll(ts.labels);
                continue;
            } else if (insn instanceof LookupSwitchInsnNode ls) {
                work.add(ls.dflt);
                work.addAll(ls.labels);
                continue;
            } else if (op == Opcodes.RET) {
                return false;
            }
            if (insn.getNext() == null) return false;
            work.add(insn.getNext());
        }
        return anyClient;
    }

    private static void guard(ClassNode owner, MethodNode m) {
        LabelNode run = new LabelNode();
        InsnList head = new InsnList();
        head.add(new MethodInsnNode(Opcodes.INVOKESTATIC, GUARD, "dedicatedServer", "()Z", false));
        head.add(new JumpInsnNode(Opcodes.IFEQ, run));
        head.add(new InsnNode(Opcodes.RETURN));
        head.add(run);
        // the jump target has the method's entry state; a class with stack map frames needs one there (unless the method already
        // starts with a frame, which describes the same state)
        boolean frames = (owner.version & 0xFFFF) >= Opcodes.V1_7;
        for (AbstractInsnNode i = m.instructions.getFirst(); i != null && !frames; i = i.getNext()) frames = i instanceof FrameNode;
        AbstractInsnNode first = m.instructions.getFirst();
        while (first != null && first.getOpcode() < 0 && !(first instanceof FrameNode)) first = first.getNext();
        if (frames && !(first instanceof FrameNode)) head.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
        m.instructions.insert(head);
        m.maxStack = Math.max(m.maxStack, 1);
    }
}
