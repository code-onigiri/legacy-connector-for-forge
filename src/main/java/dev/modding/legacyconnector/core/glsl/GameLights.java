package dev.modding.legacyconnector.core.glsl;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * The GL state of the game's two diffuse lights as legacy code changes it: 1.16 drew the game's lighting as {@code GL_LIGHT0} and {@code GL_LIGHT1}
 * (diffuse 0.6, no ambient, light model ambient 0.4, which 1.17+ shaders hard-code), and a mod could recolour or move them with {@code glLight}
 * between its draws (a tint for one item layer, say). What a mod set holds until the game sets its lights up again ({@code RenderSystem.setShaderLights},
 * which is where 1.16 called {@code setupLevelDiffuseLighting} and its item and GUI variants) or an attribute pop restores it. The fixed-function
 * programs ({@link FixedFunctionPrograms#shading}) and a 1.16 mod's GLSL ({@link LegacyFixedState#gameLighting}) light with it; with the game's values
 * they compute what the game's shaders do. Render thread only.
 */
public final class GameLights {
    private GameLights() {}

    public static final int GL_LIGHT0 = 0x4000, GL_AMBIENT = 0x1200, GL_DIFFUSE = 0x1201, GL_SPECULAR = 0x1202, GL_POSITION = 0x1203;
    public static final int GL_LIGHT_MODEL_AMBIENT = 0x0B53;

    /** The values 1.16's lighting setup gave both lights and the light model. */
    static final float DIFFUSE = 0.6F, MODEL_AMBIENT = 0.4F;

    /** One state of the two lights: colours, the light model ambient, and the eye-space direction a mod set (null: the game's). */
    public static final class State {
        final float[][] diffuse = {{DIFFUSE, DIFFUSE, DIFFUSE, 1}, {DIFFUSE, DIFFUSE, DIFFUSE, 1}};
        final float[][] ambient = {{0, 0, 0, 1}, {0, 0, 0, 1}};
        final float[] model = {MODEL_AMBIENT, MODEL_AMBIENT, MODEL_AMBIENT, 1};
        final Vector3f[] eyeDirection = new Vector3f[2];

        State copy() {
            State s = new State();
            for (int i = 0; i < 2; i++) {
                System.arraycopy(diffuse[i], 0, s.diffuse[i], 0, 4);
                System.arraycopy(ambient[i], 0, s.ambient[i], 0, 4);
                s.eyeDirection[i] = eyeDirection[i] == null ? null : new Vector3f(eyeDirection[i]);
            }
            System.arraycopy(model, 0, s.model, 0, 4);
            return s;
        }

        /** The light's diffuse colour (rgb). */
        public float[] diffuse(int light) {
            return diffuse[light];
        }

        /** GL's ambient term of the lit colour: the light model's plus each light's (materials follow the vertex colour, 1.16's colour material). */
        public float[] ambientSum() {
            return new float[] {model[0] + ambient[0][0] + ambient[1][0], model[1] + ambient[0][1] + ambient[1][1], model[2] + ambient[0][2] + ambient[1][2]};
        }

        /**
         * The direction of {@code light} in the space the draw's normals are in, for {@code modelView} the draw's model-view matrix (GL kept the
         * direction in eye space, normals reach it through the model-view's normal matrix, so the dot product is taken with the direction brought back
         * through that matrix's transpose); null when the game's direction is in force.
         */
        public Vector3f direction(int light, Matrix4f modelView) {
            Vector3f eye = eyeDirection[light];
            if (eye == null) return null;
            Matrix3f normal = new Matrix3f(modelView).invert().transpose();
            return normal.transformTranspose(new Vector3f(eye)).normalize();
        }
    }

    private static State current = new State();

    public static State current() {
        return current;
    }

    /** The game set its lights up ({@code setShaderLights}): the colours and directions are the game's again. */
    public static void reset() {
        if (!isDefault()) current = new State();
    }

    public static boolean isDefault() {
        State s = current;
        if (s.eyeDirection[0] != null || s.eyeDirection[1] != null) return false;
        for (int i = 0; i < 2; i++) {
            for (int c = 0; c < 3; c++) {
                if (s.diffuse[i][c] != DIFFUSE || s.ambient[i][c] != 0) return false;
            }
        }
        return s.model[0] == MODEL_AMBIENT && s.model[1] == MODEL_AMBIENT && s.model[2] == MODEL_AMBIENT;
    }

    /** {@code glLight(light, pname, params)} with {@code modelView} the model-view matrix of the call; lights other than the game's two are not drawn. */
    public static void light(int light, int pname, float[] p, Matrix4f modelView) {
        int i = light - GL_LIGHT0;
        if (i < 0 || i > 1 || p == null || p.length < 4) return;
        switch (pname) {
            case GL_DIFFUSE -> System.arraycopy(p, 0, current.diffuse[i], 0, 4);
            case GL_AMBIENT -> System.arraycopy(p, 0, current.ambient[i], 0, 4);
            case GL_POSITION -> {
                // GL keeps the position in eye space (through the model-view matrix of the call); a directional light (w 0) points from there
                Vector4f eye = new Vector4f(p[0], p[1], p[2], p[3]).mul(modelView);
                current.eyeDirection[i] = new Vector3f(eye.x, eye.y, eye.z).normalize();
            }
            default -> {
                // specular: GL's colour material leaves the material's specular at black, so it adds nothing
            }
        }
    }

    public static void lightModel(int pname, float[] p) {
        if (pname == GL_LIGHT_MODEL_AMBIENT && p != null && p.length >= 4) System.arraycopy(p, 0, current.model, 0, 4);
    }

    /** A copy of the state (an attribute push), and putting one back (its pop). */
    public static State save() {
        return current.copy();
    }

    public static void restore(State s) {
        if (s != null) current = s.copy();
    }
}
