package legacyconnector.v1_12_2.net.minecraftforge.fml.common.asm.transformers;

/**
 * FML's runtime deobfuscation (notch to SRG names) of Minecraft classes. Legacy mod classes are already remapped by the loader and
 * Minecraft's own classes are not loaded through legacy transformers, so classes pass through unchanged and names map to themselves.
 * Coremods construct it themselves to read Minecraft classes in SRG form (HookLib-based coremods do while setting up their transformer).
 */
public class DeobfuscationTransformer implements legacyconnector.v1_12_2.net.minecraft.launchwrapper.IClassTransformer,
        legacyconnector.v1_12_2.net.minecraft.launchwrapper.IClassNameTransformer {
    public DeobfuscationTransformer() {
    }

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        return bytes;
    }

    @Override
    public String remapClassName(String name) {
        return name;
    }

    @Override
    public String unmapClassName(String name) {
        return name;
    }
}
