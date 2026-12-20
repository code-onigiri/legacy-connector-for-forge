package dev.modding.legacyconnector.loader.transform;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.objectweb.asm.ConstantDynamic;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * FML's SideTransformer: fields and methods annotated {@code @SideOnly(Side.CLIENT)} do not exist on a dedicated
 * server (and {@code SERVER} ones not on the client). Mods relied on it, e.g. by declaring client-only method
 * signatures in common classes; keeping them would make verification load client classes on the server.
 *
 * <p>Lambdas and method references compile to private synthetic {@code lambda$...} methods; when the only user of
 * one was a removed method, its body (which may reference client-only classes) would stay behind, so those orphans are
 * removed too (iterated to a fixed point, never when anything remaining still refers to them). The idea follows
 * Sinytra Connector's {@code EnvironmentStripperTransformer} (MIT, see THIRD_PARTY_NOTICES.md); the code is our own.
 */
public final class SideOnlyStripper {
    private SideOnlyStripper() {}

    /**
     * Creative-listing methods ({@code Block.getSubBlocks}, {@code Item.getSubItems}; srg and mapped names) are annotated client-only in
     * Forge, but the layer asks them on both sides: they decide which subtypes (and so which registry keys) a legacy item has, and a
     * dedicated server without them registers other keys than its clients (the join fails with "registries with unknown keys").
     */
    private static boolean listsSubtypes(MethodNode m) {
        return switch (m.name) {
            case "getSubBlocks", "getSubItems", "func_149666_a", "func_150895_a" -> true;
            default -> false;
        };
    }

    /**
     * Helpers a mod's listing method calls in another of its classes (Simply Jetpacks: {@code ItemPack.getSubItems} asks each
     * {@code PackBase.addSubItems}). They are client-only too, but the listing kept above calls them on the server; stripped, it throws
     * NoSuchMethodError and the server registers fewer subtypes than its clients. Kept when nothing in them names a client class.
     */
    private static boolean listingHelper(MethodNode m) {
        String n = m.name.toLowerCase(java.util.Locale.ROOT);
        return (n.contains("subitems") || n.contains("subblocks") || n.contains("subtypes")) && !namesClientClass(m);
    }

    /** A method named like a subtype listing ({@code addSubItems}, {@code getSubBlocks}, ...). */
    private static boolean subtypeNamed(MethodNode m) {
        String n = m.name.toLowerCase(java.util.Locale.ROOT);
        return n.contains("subitems") || n.contains("subblocks") || n.contains("subtypes");
    }

    /** True when the method's descriptor or code names a type of a {@code client} package (the game's, Forge's, FML's or the mod's own). */
    private static boolean namesClientClass(MethodNode m) {
        if (m.desc.contains("/client/") || m.signature != null && m.signature.contains("/client/")) return true;
        if (m.instructions == null) return false;
        for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            String ref = null;
            if (insn instanceof MethodInsnNode c) ref = c.owner + c.desc;
            else if (insn instanceof org.objectweb.asm.tree.FieldInsnNode f) ref = f.owner + f.desc;
            else if (insn instanceof org.objectweb.asm.tree.TypeInsnNode t) ref = t.desc;
            else if (insn instanceof InvokeDynamicInsnNode) return true;
            else if (insn instanceof LdcInsnNode l && l.cst instanceof org.objectweb.asm.Type t) ref = t.getDescriptor();
            else if (insn instanceof org.objectweb.asm.tree.MultiANewArrayInsnNode a) ref = a.desc;
            if (ref != null && ref.contains("/client/")) return true;
        }
        if (m.tryCatchBlocks != null) for (var t : m.tryCatchBlocks) if (t.type != null && t.type.contains("/client/")) return true;
        return false;
    }

    /** Block.registerBlockIcons / Item.registerIcons (srg and mapped names): where a block or item fills its icon arrays. */
    private static boolean registersIcons(MethodNode m) {
        return switch (m.name) {
            case "registerIcons", "registerBlockIcons", "func_94581_a", "func_149651_a" -> true;
            default -> false;
        };
    }

    /**
     * True when the method names no client type other than the shim's icon types (it runs on a server without client classes). Calls into
     * the mod's own helpers count as common: Gany's Nether builds its texture names with {@code Utils.getItemTexture}, and its sceptre caps
     * list one subtype per icon, so dropping the registrar left the array null and the item with metadata 0 only.
     */
    private static boolean onlyTouchesCommonTypes(ClassNode node, MethodNode m, String shimPrefix) {
        if (m.instructions == null) return false;
        String icon = "L" + shimPrefix + "net/minecraft/util/IIcon;";
        String register = shimPrefix + "net/minecraft/client/renderer/texture/IIconRegister";
        for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            String owner, desc;
            if (insn instanceof MethodInsnNode c) {
                owner = c.owner;
                desc = c.desc;
            } else if (insn instanceof org.objectweb.asm.tree.FieldInsnNode f) {
                owner = f.owner;
                desc = f.desc;
            } else if (insn instanceof org.objectweb.asm.tree.TypeInsnNode t) {
                owner = t.desc;
                desc = "";
            } else if (insn instanceof InvokeDynamicInsnNode) {
                return false;
            } else {
                continue;
            }
            if (!owner.equals(register) && clientName(owner)) return false;
            if (clientName(desc.replace("L" + register + ";", "").replace(icon, ""))) return false;
        }
        return true;
    }

    /** name:desc of this class's own fields that {@code m} reads or writes. */
    private static Set<String> ownFieldsUsed(ClassNode node, MethodNode m) {
        Set<String> out = new HashSet<>();
        for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn instanceof org.objectweb.asm.tree.FieldInsnNode f && f.owner.equals(node.name)) out.add(f.name + ":" + f.desc);
        }
        return out;
    }

    /** name:desc of the fields of this class that its subtype-listing methods read or write. */
    private static Set<String> listingFields(ClassNode node) {
        Set<String> out = new HashSet<>();
        for (MethodNode m : node.methods) {
            if (!listsSubtypes(m) || m.instructions == null) continue;
            for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof org.objectweb.asm.tree.FieldInsnNode f && f.owner.equals(node.name)) out.add(f.name + ":" + f.desc);
            }
        }
        return out;
    }

    /** Orphaned synthetic lambda bodies removed so far (statistics, read by diagnostics and tests). */
    public static final AtomicInteger LAMBDAS_REMOVED = new AtomicInteger();

    /** @param side "CLIENT" or "SERVER": the side we are running on */
    public static int apply(ClassNode node, String shimPrefix, String side) {
        boolean modernForge = shimPrefix.equals("legacyconnector/v1_12_2/");
        int before = node.fields.size() + node.methods.size();
        List<MethodNode> removed = new ArrayList<>();
        if (modernForge) {
            // Client-only signatures can make common classes unlinkable on a server (and their methods unlistable).
            // Retain instance subtype callbacks for matching client/server registry IDs; the broader
            // Forge stripping policy (methods without client types, fields) needs a subtype-discovery mechanism independent of client methods.
            String annotation = "L" + shimPrefix + "net/minecraftforge/fml/relauncher/SideOnly;";
            Set<String> descriptors = Set.of(annotation);
            node.methods.removeIf(m -> {
                boolean clientTypeInSignature = m.desc.contains("L" + shimPrefix + "net/minecraft/client/")
                        || m.desc.contains("L" + shimPrefix + "net/minecraftforge/client/");
                // Instance methods too (FML's SideTransformer removed them): an event subscriber class with a client-only
                // instance method (Ender IO's ConduitGeometryUtil.addModeConnectorQuads(..., TextureAtlasSprite, ...)) cannot have
                // its methods listed on a server, so registering its handlers failed and the whole mod was taken for client-only.
                // Subtype listings stay whatever their signature (registry parity with the clients).
                boolean keptInstance = (m.access & Opcodes.ACC_STATIC) == 0 && (listsSubtypes(m) || subtypeNamed(m));
                boolean remove = "SERVER".equals(side) && !keptInstance && clientTypeInSignature
                        && (otherSide(m.visibleAnnotations, descriptors, side) || otherSide(m.invisibleAnnotations, descriptors, side));
                if (remove) removed.add(m);
                return remove;
            });
        } else {
            Set<String> descriptors = Set.of("L" + shimPrefix + "cpw/mods/fml/relauncher/SideOnly;");
            // 1.7 subtype listing may depend on icon fields initialized by registration callbacks.
            Set<String> keepMethods = new HashSet<>();
            Set<String> keepFields = new HashSet<>(listingFields(node));
            for (MethodNode m : node.methods) {
                if (registersIcons(m) && onlyTouchesCommonTypes(node, m, shimPrefix) || !listsSubtypes(m) && listingHelper(m)) {
                    keepMethods.add(m.name + m.desc);
                    keepFields.addAll(ownFieldsUsed(node, m));
                }
            }
            keepMethods.addAll(calledFromCommonCode(node, descriptors, side, keepMethods));
            for (MethodNode m : node.methods) if (keepMethods.contains(m.name + m.desc)) keepFields.addAll(ownFieldsUsed(node, m));
            node.fields.removeIf(f -> !keepFields.contains(f.name + ":" + f.desc)
                    && (otherSide(f.visibleAnnotations, descriptors, side) || otherSide(f.invisibleAnnotations, descriptors, side)));
            node.methods.removeIf(m -> {
                boolean remove = !listsSubtypes(m) && !keepMethods.contains(m.name + m.desc)
                        && (otherSide(m.visibleAnnotations, descriptors, side) || otherSide(m.invisibleAnnotations, descriptors, side));
                if (remove) removed.add(m);
                return remove;
            });
        }
        if (!removed.isEmpty()) LAMBDAS_REMOVED.addAndGet(removeOrphanLambdas(node, removed));
        return before - node.fields.size() - node.methods.size();
    }

    /**
     * Other-side methods that code staying in the same class calls (to a fixed point), when neither their signature nor their body names a
     * client type: Shadow World's Blazure scratch builds itself with its {@code @SideOnly(CLIENT)} (World, x, y, z, ax, ay, az) constructor
     * from {@code onUpdate}, which threw NoSuchMethodError on a dedicated server (1.7.10 did the same there; singleplayer worked). Kept,
     * such a member links on both sides and does what it does in singleplayer.
     */
    private static Set<String> calledFromCommonCode(ClassNode node, Set<String> descriptors, String side, Set<String> alreadyKept) {
        Set<String> otherSide = new HashSet<>();
        for (MethodNode m : node.methods) {
            if (listsSubtypes(m) || alreadyKept.contains(m.name + m.desc)) continue;
            if (otherSide(m.visibleAnnotations, descriptors, side) || otherSide(m.invisibleAnnotations, descriptors, side)) otherSide.add(m.name + m.desc);
        }
        Set<String> kept = new HashSet<>();
        if (otherSide.isEmpty()) return kept;
        List<MethodNode> work = new ArrayList<>();
        for (MethodNode m : node.methods) if (!otherSide.contains(m.name + m.desc)) work.add(m);
        while (!work.isEmpty()) {
            MethodNode m = work.remove(work.size() - 1);
            for (String ref : references(node, m)) {
                if (!otherSide.contains(ref) || kept.contains(ref)) continue;
                MethodNode target = find(node, ref);
                if (target == null || isLambdaBody(target) || !noClientTypes(target)) continue;
                kept.add(ref);
                work.add(target);
            }
        }
        return kept;
    }

    /** No client package in the signature or anything the body calls, reads, creates or casts to; no invokedynamic. */
    private static boolean noClientTypes(MethodNode m) {
        if (m.instructions == null || clientName(m.desc)) return false;
        for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn instanceof MethodInsnNode c) {
                if (clientName(c.owner) || clientName(c.desc)) return false;
            } else if (insn instanceof org.objectweb.asm.tree.FieldInsnNode f) {
                if (clientName(f.owner) || clientName(f.desc)) return false;
            } else if (insn instanceof org.objectweb.asm.tree.TypeInsnNode t) {
                if (clientName(t.desc)) return false;
            } else if (insn instanceof InvokeDynamicInsnNode) {
                return false;
            } else if (insn instanceof LdcInsnNode l && l.cst instanceof org.objectweb.asm.Type t) {
                if (clientName(t.getDescriptor())) return false;
            }
        }
        if (m.tryCatchBlocks != null) for (var tc : m.tryCatchBlocks) if (tc.type != null && clientName(tc.type)) return false;
        return true;
    }

    private static boolean clientName(String s) {
        return s != null && (s.contains("/client/") || s.contains("/Client/") || s.contains("/renderer/") || s.contains("ClientProxy") || s.contains("org/lwjgl/"));
    }

    private static boolean isLambdaBody(MethodNode m) {
        return m.name.startsWith("lambda$") && (m.access & Opcodes.ACC_SYNTHETIC) != 0 && (m.access & Opcodes.ACC_PRIVATE) != 0;
    }

    /** Removes the synthetic lambda methods only reachable from {@code removed}; returns how many. */
    private static int removeOrphanLambdas(ClassNode node, List<MethodNode> removed) {
        // Candidates: lambda bodies referenced by removed methods, plus lambdas only those reference (fixed point).
        Set<String> candidates = new HashSet<>();
        List<MethodNode> work = new ArrayList<>(removed);
        while (!work.isEmpty()) {
            MethodNode m = work.remove(work.size() - 1);
            for (String ref : references(node, m)) {
                if (candidates.contains(ref)) continue;
                MethodNode target = find(node, ref);
                if (target != null && isLambdaBody(target)) {
                    candidates.add(ref);
                    work.add(target);
                }
            }
        }
        if (candidates.isEmpty()) return 0;
        // Anything reachable from a method that stays keeps its lambdas alive (transitively).
        List<MethodNode> live = new ArrayList<>();
        for (MethodNode m : node.methods) if (!candidates.contains(m.name + m.desc)) live.add(m);
        while (!live.isEmpty()) {
            MethodNode m = live.remove(live.size() - 1);
            for (String ref : references(node, m)) {
                if (!candidates.remove(ref)) continue;
                live.add(find(node, ref));
            }
        }
        if (candidates.isEmpty()) return 0;
        node.methods.removeIf(m -> candidates.contains(m.name + m.desc));
        return candidates.size();
    }

    private static MethodNode find(ClassNode node, String nameDesc) {
        for (MethodNode m : node.methods) if (nameDesc.equals(m.name + m.desc)) return m;
        return null;
    }

    /** name+desc of every method of this class that {@code m} may use: indy/ldc handles, direct calls, name strings. */
    private static Set<String> references(ClassNode node, MethodNode m) {
        Set<String> refs = new HashSet<>();
        if (m.instructions == null) return refs;
        for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn instanceof InvokeDynamicInsnNode indy) {
                collect(node, indy.bsm, refs);
                for (Object arg : indy.bsmArgs) collect(node, arg, refs);
            } else if (insn instanceof MethodInsnNode call) {
                if (call.owner.equals(node.name)) refs.add(call.name + call.desc);
            } else if (insn instanceof LdcInsnNode ldc) {
                // Names as strings count too ($deserializeLambda$ compares implementation method names).
                if (ldc.cst instanceof String str && str.startsWith("lambda$")) {
                    for (MethodNode other : node.methods) if (other.name.equals(str)) refs.add(other.name + other.desc);
                } else {
                    collect(node, ldc.cst, refs);
                }
            }
        }
        return refs;
    }

    private static void collect(ClassNode node, Object cst, Set<String> refs) {
        if (cst instanceof Handle h) {
            if (h.getOwner().equals(node.name)) refs.add(h.getName() + h.getDesc());
        } else if (cst instanceof ConstantDynamic cd) {
            collect(node, cd.getBootstrapMethod(), refs);
            for (int i = 0; i < cd.getBootstrapMethodArgumentCount(); i++) collect(node, cd.getBootstrapMethodArgument(i), refs);
        }
    }

    private static boolean otherSide(List<AnnotationNode> annotations, Set<String> descriptors, String side) {
        if (annotations == null) return false;
        for (AnnotationNode a : annotations) {
            if (!descriptors.contains(a.desc) || a.values == null) continue;
            for (int i = 0; i + 1 < a.values.size(); i += 2) {
                if ("value".equals(a.values.get(i)) && a.values.get(i + 1) instanceof String[] e && e.length == 2 && !e[1].equals(side)) return true;
            }
        }
        return false;
    }
}
