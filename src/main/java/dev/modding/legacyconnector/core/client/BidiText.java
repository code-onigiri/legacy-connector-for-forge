package dev.modding.legacyconnector.core.client;

/**
 * Right-to-left text in visual order (Arabic shaping, bidi reordering) with ICU4J, as 1.7.10's font renderer did for bidi languages. Kept
 * out of the shim's font renderer: ICU is a client library, absent on a dedicated server, and a shim class whose code names an ICU type
 * (a catch of {@code ArabicShapingException}) could not have its frames recomputed there. A coremod or mixin transform of the font
 * renderer then failed the class, and with it every legacy mod whose item names the font renderer in a method signature (preInit).
 */
public final class BidiText {
    private BidiText() {}

    public static String reorder(String text) {
        try {
            com.ibm.icu.text.Bidi bidi = new com.ibm.icu.text.Bidi(new com.ibm.icu.text.ArabicShaping(8).shape(text), 127);
            bidi.setReorderingMode(0);
            return bidi.writeReordered(2);
        } catch (com.ibm.icu.text.ArabicShapingException | RuntimeException | LinkageError e) {
            return text;
        }
    }
}
