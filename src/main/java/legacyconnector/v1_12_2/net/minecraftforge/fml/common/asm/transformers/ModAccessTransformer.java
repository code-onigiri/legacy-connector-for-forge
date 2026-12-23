package legacyconnector.v1_12_2.net.minecraftforge.fml.common.asm.transformers;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.jar.Attributes;
import java.util.jar.JarFile;

/** The rules files mods name in their jar's {@code FMLAT} manifest entry. The loader applies them (see {@link AccessTransformer}); this keeps the list. */
public class ModAccessTransformer extends AccessTransformer {
    public static final Attributes.Name FMLAT = new Attributes.Name("FMLAT");
    private static final Map<String, String> embedded = new HashMap<>();

    public ModAccessTransformer() throws Exception {
        super(ModAccessTransformer.class);
        mcc$rules.addAll(embedded.values());
    }

    /** Notes the rules files a jar names (space separated, under its {@code META-INF}). */
    public static void addJar(JarFile jar, String atList) throws IOException {
        if (atList == null) return;
        for (String at : atList.trim().split("\\s+")) {
            if (!at.isEmpty()) embedded.put(jar.getName() + "!META-INF/" + at, at);
        }
    }
}
