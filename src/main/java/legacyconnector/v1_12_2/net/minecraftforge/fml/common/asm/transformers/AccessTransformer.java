package legacyconnector.v1_12_2.net.minecraftforge.fml.common.asm.transformers;

import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.Multimap;
import com.google.common.io.CharSource;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * FML's access transformer, which coremods subclass with a rules file of their own. The shim's classes are public and not final, as if every
 * mod's rules were applied already (rules for other mods' classes, named in a jar's {@code FMLAT} entry, are applied by the loader), so the
 * rules are noted and no class is changed.
 */
public class AccessTransformer implements legacyconnector.v1_12_2.net.minecraft.launchwrapper.IClassTransformer {
    /** The rules this transformer was given, file names and lines, in order. */
    protected final List<String> mcc$rules = new ArrayList<>();

    /** FML's parsed rules by class. Coremods read this map and the fields of {@link Modifier} by reflection to rename rules; nothing is parsed, so it is empty. */
    private Multimap<String, Modifier> modifiers = ArrayListMultimap.create();

    /** One parsed rule, as reflective readers expect it. */
    static class Modifier {
        public String name = "";
        public String desc = "";
        public int oldAccess;
        public int newAccess;
        public int targetAccess;
        public boolean changeFinal;
        public boolean markFinal;
        protected boolean modifyClassVisibility;
    }

    public AccessTransformer() throws IOException {
        this("forge_at.cfg");
    }

    protected AccessTransformer(String rulesFile) throws IOException {
        if (rulesFile != null) mcc$rules.add(rulesFile);
    }

    AccessTransformer(Class<? extends AccessTransformer> dummyClass) {
    }

    /** More rules, from any text source (a config option, a file of the instance). */
    protected void processATFile(CharSource rulesResource) throws IOException {
        for (String line : rulesResource.readLines()) {
            int comment = line.indexOf('#');
            String rule = (comment < 0 ? line : line.substring(0, comment)).trim();
            if (!rule.isEmpty()) mcc$rules.add(rule);
        }
    }

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        return bytes;
    }

    protected Multimap<String, Modifier> getModifiers() {
        return modifiers;
    }

    boolean isEmpty() {
        return modifiers.isEmpty();
    }
}
