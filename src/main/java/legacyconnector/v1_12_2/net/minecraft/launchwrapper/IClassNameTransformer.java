package legacyconnector.v1_12_2.net.minecraft.launchwrapper;

/** LaunchWrapper's class name transformer (FML's deobfuscation implements it): maps a class name to the name it is loaded under, and back. */
public interface IClassNameTransformer {
    String unmapClassName(String name);

    String remapClassName(String name);
}
