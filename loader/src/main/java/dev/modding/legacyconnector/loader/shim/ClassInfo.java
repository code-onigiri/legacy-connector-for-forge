package dev.modding.legacyconnector.loader.shim;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal structural view of a class: hierarchy plus member signatures. Used for link checking and for
 * resolving which class actually declares a member referenced through a subclass.
 */
public final class ClassInfo {
    public final String name;
    public final String superName;
    public final List<String> interfaces;
    public final int access;
    /** Keyed by {@code name + descriptor}. Value is the member access flags. */
    public final Map<String, Integer> methods = new HashMap<>();
    /** Keyed by {@code name + ":" + descriptor}. */
    public final Map<String, Integer> fields = new HashMap<>();
    /**
     * The supertypes as the class's own jar names them before translation ({@code [super, interfaces...]}; notch names in a reobfuscated jar), set for the
     * classes {@code LegacyJarTransformer.scan} returns: another jar's subclass of such a class finds the vanilla members it inherits through them.
     */
    public String[] originalSupers;
    /** The name the class has in its own jar before translation (a default-package class is renamed into a package), set like {@link #originalSupers}. */
    public String originalName;
    /**
     * For a mixin accessor interface of a 1.20.1 peer jar: the accessors and invokers its own translation stands in (they leave the interface, or the interface
     * its config), keyed {@code owner.name+desc} to the helper, in the forms of {@code Mixin1201.Stats.standIns} and {@code instanceStandIns}. Another jar
     * of the set that calls them (an add-on calling its base mod's accessor) redirects its calls the same way. Empty for every other class.
     */
    public final Map<String, String> staticStandIns = new HashMap<>();
    public final Map<String, String> instanceStandIns = new HashMap<>();
    /**
     * Invokers of a peer jar's mixin accessor interface that its translation re-declares with the 1.21.1 descriptor ({@code Mixin1201.Reshaped}, encoded):
     * {@code owner.name+oldDesc} to "newDesc|old index per new parameter|supplier per new parameter". Another jar's calls go through the same bridge.
     */
    public final Map<String, String> reshapedInvokers = new HashMap<>();
    /**
     * For a class of an in-place (Forge 1.16.5 to 1.20.1) peer jar: its own methods that its translation renamed because they collided with a game method
     * the class calls by SRG id ({@code SelfCallCollisions}), as {@code name+desc} in the jar's names before translation. Another jar of the set that calls
     * or overrides them follows the rename. Empty for every other class.
     */
    public final java.util.Set<String> selfCallRenamed = new java.util.HashSet<>();

    public ClassInfo(String name, String superName, List<String> interfaces, int access) {
        this.name = name;
        this.superName = superName;
        this.interfaces = interfaces;
        this.access = access;
    }

    public static ClassInfo of(org.objectweb.asm.tree.ClassNode node) {
        ClassInfo info = new ClassInfo(node.name, node.superName, List.copyOf(node.interfaces), node.access);
        for (var f : node.fields) info.fields.put(f.name + ":" + f.desc, f.access);
        for (var m : node.methods) info.methods.put(m.name + m.desc, m.access);
        return info;
    }

    public boolean hasMethod(String name, String desc) {
        return methods.containsKey(name + desc);
    }

    public boolean hasField(String name, String desc) {
        return fields.containsKey(name + ":" + desc);
    }

    /** Field names only; virtual-field accessors are matched by name and owner type. */
    public boolean hasFieldNamed(String name) {
        String prefix = name + ":";
        for (String key : fields.keySet()) {
            if (key.startsWith(prefix)) return true;
        }
        return false;
    }
}
