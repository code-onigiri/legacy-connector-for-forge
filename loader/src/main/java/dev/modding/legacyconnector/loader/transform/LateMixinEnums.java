package dev.modding.legacyconnector.loader.transform;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.TypeInsnNode;

/**
 * GTNH's mods list their late mixins (those on other mods' classes) in an enum of {@code MixinBuilder}s, or build the list in
 * {@code ILateMixinLoader.getMixins}, instead of the config's json. Both are read here, not run: an entry that only names mixins, required
 * mods and the late phase applies whenever those mods are there, so its mixins can join the config. GT New Horizons' core mod registers
 * Biomes O' Plenty's fences this way and its recipes stop without them.
 */
final class LateMixinEnums {
    private static final String BUILDERS = "com/gtnewhorizon/gtnhmixins/builders/";

    private LateMixinEnums() {}

    /**
     * Names, relative to the config's package, of the mixins for both sides that every entry applies unconditionally. Entries with any other call
     * (a config option, an excluded mod) are the mod's decision and stay out; so do client mixins, which patch the old renderer's drawing.
     */
    static Set<String> unconditional(Collection<ClassNode> classes) {
        Set<String> out = new HashSet<>();
        for (ClassNode node : classes) {
            for (var method : node.methods) {
                if (node.interfaces.stream().anyMatch(i -> i.endsWith("com/gtnewhorizon/gtnhmixins/ILateMixinLoader"))
                        && method.name.equals("getMixins") && method.desc.equals("(Ljava/util/Set;)Ljava/util/List;")) out.addAll(readList(method));
            }
            if (!"java/lang/Enum".equals(node.superName)) continue;
            for (var method : node.methods) {
                if (method.name.equals("<clinit>")) read(node, method, out);
            }
        }
        return out;
    }

    /**
     * {@code getMixins} as a list filled by {@code add("name")} calls (Gadomancy's, which adds a golem type to Thaumcraft's enum). Only the
     * questions whether a mod is there and whether this is the client may decide what is added; anything else leaves the whole list out.
     */
    private static List<String> readList(org.objectweb.asm.tree.MethodNode method) {
        List<String> out = new ArrayList<>();
        Set<org.objectweb.asm.tree.LabelNode> client = new HashSet<>();
        String constant = null, question = null;
        for (var insn : method.instructions) {
            if (insn instanceof org.objectweb.asm.tree.LabelNode label) {
                client.remove(label);
            } else if (insn instanceof LdcInsnNode ldc) {
                constant = ldc.cst instanceof String s ? s : null;
            } else if (insn instanceof MethodInsnNode call) {
                String name = call.owner.substring(call.owner.lastIndexOf('/') + 1) + "." + call.name;
                switch (name) {
                    case "List.add", "ArrayList.add" -> {
                        if (constant == null) return List.of();
                        if (client.isEmpty()) out.add(constant);
                    }
                    case "Set.contains", "Side.isClient" -> question = name;
                    case "ArrayList.<init>", "FMLLaunchHandler.side" -> {}
                    default -> {
                        return List.of();
                    }
                }
                constant = null;
            } else if (insn instanceof org.objectweb.asm.tree.JumpInsnNode jump) {
                // "if (question) { ... }" and nothing else: no negation, no else, no loop
                if (jump.getOpcode() != Opcodes.IFEQ || question == null || method.instructions.indexOf(jump.label) < method.instructions.indexOf(jump)) return List.of();
                if (question.equals("Side.isClient")) client.add(jump.label);
                question = null;
            }
        }
        return out;
    }

    private static void read(ClassNode owner, org.objectweb.asm.tree.MethodNode method, Set<String> out) {
        List<String> strings = new ArrayList<>(), mixins = new ArrayList<>();
        boolean open = false, late = false, plain = true;
        for (var insn : method.instructions) {
            if (insn instanceof TypeInsnNode type && type.getOpcode() == Opcodes.NEW && type.desc.endsWith(BUILDERS + "MixinBuilder")) {
                open = plain = true;
                late = false;
                strings.clear();
                mixins.clear();
            } else if (!open) {
                continue;
            } else if (insn instanceof LdcInsnNode ldc && ldc.cst instanceof String s) {
                strings.add(s);
            } else if (insn instanceof FieldInsnNode field && field.owner.endsWith(BUILDERS + "IBaseTransformer$Phase")) {
                late = field.name.equals("LATE");
            } else if (insn instanceof MethodInsnNode call && call.owner.endsWith(BUILDERS + "MixinBuilder")) {
                switch (call.name) {
                    case "addCommonMixins" -> mixins.addAll(strings);
                    case "<init>", "addClientMixins", "addRequiredMod", "setPhase" -> {}
                    default -> plain = false;
                }
                strings.clear();
            } else if (insn instanceof MethodInsnNode call && call.name.equals("<init>") && call.owner.equals(owner.name)) {
                if (late && plain) out.addAll(mixins);
                open = false;
            }
        }
    }
}
