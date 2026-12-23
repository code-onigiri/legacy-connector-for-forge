package dev.modding.legacyconnector.core.client;

/**
 * The colour a legacy living renderer lays over its model ({@code getColorMultiplier}: a fusing creeper's white flash, a mod mob's own colour), as what
 * modern entity drawing has for it: the overlay texture's white and the vertex colour. The old game mixed every texel toward the colour by its alpha.
 *
 * @param white the overlay texture's column (0 none to 15), each a twentieth of white
 */
public record LivingTint(int white, float r, float g, float b) {

    /** Null for a colour without alpha: nothing is laid over. */
    public static LivingTint of(int argb) {
        float a = (argb >>> 24) / 255.0F;
        if (a <= 0.0F) return null;
        float r = (argb >> 16 & 255) / 255.0F, g = (argb >> 8 & 255) / 255.0F, b = (argb & 255) / 255.0F;
        // the part all three channels share is white (a vertex colour only darkens); the vertex colour takes away what a channel has less of
        float least = Math.min(r, Math.min(g, b));
        float white = Math.min(0.75F, a * least);
        float dark = (1.0F - a) / (1.0F - white);
        if (least >= 1.0F) return new LivingTint(column(white), 1.0F, 1.0F, 1.0F);
        float span = Math.max(r, Math.max(g, b)) - least;
        if (span <= 0.0F) {   // grey: every channel keeps the same share of the texel
            float keep = Math.min(1.0F, dark);
            return new LivingTint(column(white), keep, keep, keep);
        }
        return new LivingTint(column(white), channel(r, least, dark), channel(g, least, dark), channel(b, least, dark));
    }

    private static float channel(float value, float least, float dark) {
        return Math.min(1.0F, dark + (1.0F - dark) * (value - least) / (1.0F - least));
    }

    private static int column(float white) {
        return Math.min(15, Math.round(white * 20.0F));
    }

    public boolean coloured() {
        return r < 1.0F || g < 1.0F || b < 1.0F;
    }
}
