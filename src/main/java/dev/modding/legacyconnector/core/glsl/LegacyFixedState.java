package dev.modding.legacyconnector.core.glsl;

import java.util.function.BiConsumer;
import org.joml.Matrix4f;

/**
 * The fixed-function lighting state legacy code sets ({@code glLight*}, {@code glMaterial*}, {@code glLightModel*}) that a translated
 * program reads through {@code gl_LightSource[]}, {@code gl_FrontMaterial}, {@code gl_LightModel} and the derived products
 * ({@code gl_FrontLightProduct[]}, {@code gl_FrontLightModelProduct}). Starts at OpenGL's initial values. Positions and directions are
 * stored in eye space (transformed by the modelview matrix of the call, as GL did). Pure state, no GL calls: the shader uploads
 * {@link #forEachUniform} when a draw applies the program.
 */
public final class LegacyFixedState {
    public static final int GL_LIGHT0 = 0x4000, GL_AMBIENT = 0x1200, GL_DIFFUSE = 0x1201, GL_SPECULAR = 0x1202, GL_POSITION = 0x1203,
            GL_SPOT_DIRECTION = 0x1204, GL_SPOT_EXPONENT = 0x1205, GL_SPOT_CUTOFF = 0x1206, GL_CONSTANT_ATTENUATION = 0x1207,
            GL_LINEAR_ATTENUATION = 0x1208, GL_QUADRATIC_ATTENUATION = 0x1209, GL_EMISSION = 0x1600, GL_SHININESS = 0x1601,
            GL_AMBIENT_AND_DIFFUSE = 0x1602, GL_LIGHT_MODEL_AMBIENT = 0x0B53;

    private static final class Light {
        float[] ambient = {0, 0, 0, 1}, diffuse = {0, 0, 0, 1}, specular = {0, 0, 0, 1}, position = {0, 0, 1, 0}, spotDirection = {0, 0, -1};
        float spotExponent, spotCutoff = 180f, constant = 1f, linear, quadratic;
    }

    private final Light[] lights = new Light[8];
    private float[] emission = {0, 0, 0, 1}, mAmbient = {0.2f, 0.2f, 0.2f, 1}, mDiffuse = {0.8f, 0.8f, 0.8f, 1}, mSpecular = {0, 0, 0, 1};
    private float shininess;
    private float[] modelAmbient = {0.2f, 0.2f, 0.2f, 1};
    private int revision;

    public LegacyFixedState() {
        reset();
    }

    public synchronized void reset() {
        for (int i = 0; i < 8; i++) lights[i] = new Light();
        lights[0].diffuse = new float[] {1, 1, 1, 1};
        lights[0].specular = new float[] {1, 1, 1, 1};
        emission = new float[] {0, 0, 0, 1};
        mAmbient = new float[] {0.2f, 0.2f, 0.2f, 1};
        mDiffuse = new float[] {0.8f, 0.8f, 0.8f, 1};
        mSpecular = new float[] {0, 0, 0, 1};
        shininess = 0;
        modelAmbient = new float[] {0.2f, 0.2f, 0.2f, 1};
        revision++;
    }

    /** Counts changes, so a caller can tell when something it uploaded is stale. */
    public synchronized int revision() {
        return revision;
    }

    /** {@code glLight(light, pname, params)}; {@code modelView} is the matrix current at the call (null = identity), applied to positions. */
    public synchronized void light(int light, int pname, float[] p, Matrix4f modelView) {
        int i = light - GL_LIGHT0;
        if (i < 0 || i >= 8 || p == null) return;
        Light l = lights[i];
        switch (pname) {
            case GL_AMBIENT -> l.ambient = color(p);
            case GL_DIFFUSE -> l.diffuse = color(p);
            case GL_SPECULAR -> l.specular = color(p);
            case GL_POSITION -> {
                if (p.length < 3) return;
                float w = p.length > 3 ? p[3] : 1f;
                float x = p[0], y = p[1], z = p[2];
                if (modelView != null) {
                    org.joml.Vector4f v = new org.joml.Vector4f(x, y, z, w).mul(modelView);
                    x = v.x;
                    y = v.y;
                    z = v.z;
                    w = v.w;
                }
                l.position = new float[] {x, y, z, w};
            }
            case GL_SPOT_DIRECTION -> {
                if (p.length < 3) return;
                float x = p[0], y = p[1], z = p[2];
                if (modelView != null) {
                    org.joml.Vector4f v = new org.joml.Vector4f(x, y, z, 0f).mul(modelView);
                    x = v.x;
                    y = v.y;
                    z = v.z;
                }
                l.spotDirection = new float[] {x, y, z};
            }
            case GL_SPOT_EXPONENT -> l.spotExponent = p[0];
            case GL_SPOT_CUTOFF -> l.spotCutoff = p[0];
            case GL_CONSTANT_ATTENUATION -> l.constant = p[0];
            case GL_LINEAR_ATTENUATION -> l.linear = p[0];
            case GL_QUADRATIC_ATTENUATION -> l.quadratic = p[0];
            default -> {
                return;
            }
        }
        revision++;
    }

    /** {@code glMaterial(face, pname, params)}: the back face has no built-in of its own in the translation, so every face sets the front. */
    public synchronized void material(int pname, float[] p) {
        if (p == null || p.length == 0) return;
        switch (pname) {
            case GL_AMBIENT -> mAmbient = color(p);
            case GL_DIFFUSE -> mDiffuse = color(p);
            case GL_AMBIENT_AND_DIFFUSE -> {
                mAmbient = color(p);
                mDiffuse = color(p);
            }
            case GL_SPECULAR -> mSpecular = color(p);
            case GL_EMISSION -> emission = color(p);
            case GL_SHININESS -> shininess = p[0];
            default -> {
                return;
            }
        }
        revision++;
    }

    public synchronized void lightModel(int pname, float[] p) {
        if (pname == GL_LIGHT_MODEL_AMBIENT && p != null) {
            modelAmbient = color(p);
            revision++;
        }
    }

    private static float[] color(float[] p) {
        return new float[] {p[0], p.length > 1 ? p[1] : 0f, p.length > 2 ? p[2] : 0f, p.length > 3 ? p[3] : 1f};
    }

    private static float[] mul(float[] a, float[] b) {
        return new float[] {a[0] * b[0], a[1] * b[1], a[2] * b[2], a[3] * b[3]};
    }

    /** gl_LightSource.halfVector: normalize(normalize(VP) + (0,0,1)) for the infinite viewer. */
    static float[] halfVector(float[] pos) {
        float x = pos[0], y = pos[1], z = pos[2];
        float vl = (float) Math.sqrt(x * x + y * y + z * z);
        if (vl > 0) {
            x /= vl;
            y /= vl;
            z /= vl;
        }
        z += 1f;
        float len = (float) Math.sqrt(x * x + y * y + z * z);
        if (len > 0) {
            x /= len;
            y /= len;
            z /= len;
        }
        return new float[] {x, y, z, 0f};
    }

    /** Hands every uniform the translated structs declare ({@code lc_LightSource[i].ambient}, ...) to {@code out} with its value. */
    public synchronized void forEachUniform(BiConsumer<String, float[]> out) {
        for (int i = 0; i < 8; i++) {
            Light l = lights[i];
            String p = "lc_LightSource[" + i + "].";
            out.accept(p + "ambient", l.ambient);
            out.accept(p + "diffuse", l.diffuse);
            out.accept(p + "specular", l.specular);
            out.accept(p + "position", l.position);
            out.accept(p + "halfVector", halfVector(l.position));
            out.accept(p + "spotDirection", l.spotDirection);
            out.accept(p + "spotExponent", new float[] {l.spotExponent});
            out.accept(p + "spotCutoff", new float[] {l.spotCutoff});
            out.accept(p + "spotCosCutoff", new float[] {l.spotCutoff >= 180f ? -1f : (float) Math.cos(Math.toRadians(l.spotCutoff))});
            out.accept(p + "constantAttenuation", new float[] {l.constant});
            out.accept(p + "linearAttenuation", new float[] {l.linear});
            out.accept(p + "quadraticAttenuation", new float[] {l.quadratic});
            out.accept("lc_LightProduct[" + i + "].ambient", mul(l.ambient, mAmbient));
            out.accept("lc_LightProduct[" + i + "].diffuse", mul(l.diffuse, mDiffuse));
            out.accept("lc_LightProduct[" + i + "].specular", mul(l.specular, mSpecular));
        }
        out.accept("lc_LightModel.ambient", modelAmbient);
        out.accept("lc_FrontMaterial.emission", emission);
        out.accept("lc_FrontMaterial.ambient", mAmbient);
        out.accept("lc_FrontMaterial.diffuse", mDiffuse);
        out.accept("lc_FrontMaterial.specular", mSpecular);
        out.accept("lc_FrontMaterial.shininess", new float[] {shininess});
        float[] scene = mul(modelAmbient, mAmbient);
        out.accept("lc_LightModelProduct.sceneColor", new float[] {emission[0] + scene[0], emission[1] + scene[1], emission[2] + scene[2], emission[3] + scene[3]});
    }

    /**
     * The GL lighting state 1.16's {@code GlStateManager.setupLevelDiffuseLighting} (and the item and GUI variants built on it) left for the game's two
     * diffuse lights: {@code GL_LIGHT0}/{@code GL_LIGHT1} at the directions {@code light0}/{@code light1} (w 0, through {@code modelView} as GL
     * transformed them), diffuse 0.6, no ambient or specular, light model ambient 0.4; materials at GL's initial values. 1.17+ keeps these directions as
     * shader lights, which a 1.16 mod's GLSL reads as {@code gl_LightSource[0..1]}. Colours and directions a 1.16 mod set with {@code glLight} since
     * the game set its lights up are those ({@link GameLights}).
     */
    public static LegacyFixedState gameLighting(float[] light0, float[] light1, Matrix4f modelView) {
        LegacyFixedState s = new LegacyFixedState();
        GameLights.State game = GameLights.current();
        float[][] dirs = {light0, light1};
        for (int i = 0; i < 2; i++) {
            org.joml.Vector3f own = game.eyeDirection[i];
            if (own != null) {
                s.light(GL_LIGHT0 + i, GL_POSITION, new float[] {own.x, own.y, own.z, 0f}, new Matrix4f()); // already in eye space
            } else {
                if (dirs[i] == null) continue;
                s.light(GL_LIGHT0 + i, GL_POSITION, new float[] {dirs[i][0], dirs[i][1], dirs[i][2], 0f}, modelView);
            }
            float[] d = game.diffuse(i);
            s.light(GL_LIGHT0 + i, GL_DIFFUSE, new float[] {d[0], d[1], d[2], d[3]}, null);
            float[] a = game.ambient[i];
            s.light(GL_LIGHT0 + i, GL_AMBIENT, new float[] {a[0], a[1], a[2], a[3]}, null);
            s.light(GL_LIGHT0 + i, GL_SPECULAR, new float[] {0f, 0f, 0f, 1f}, null);
        }
        float[] m = game.model;
        s.lightModel(GL_LIGHT_MODEL_AMBIENT, new float[] {m[0], m[1], m[2], m[3]});
        return s;
    }

    // ------------------------------------------------------------------ the process-wide state the legacy calls write

    private static final LegacyFixedState CURRENT = new LegacyFixedState();

    public static LegacyFixedState current() {
        return CURRENT;
    }

    /** Legacy {@code glLight*}: flushes batched geometry of a bound program first (it was drawn with the old state), then sets. */
    public static void glLight(int light, int pname, float[] p) {
        LegacyPrograms.stateAboutToChange();
        CURRENT.light(light, pname, p, modelView());
    }

    public static void glMaterial(int pname, float[] p) {
        LegacyPrograms.stateAboutToChange();
        CURRENT.material(pname, p);
    }

    public static void glLightModel(int pname, float[] p) {
        LegacyPrograms.stateAboutToChange();
        CURRENT.lightModel(pname, p);
    }

    private static Matrix4f modelView() {
        try {
            java.nio.FloatBuffer b = java.nio.FloatBuffer.allocate(16);
            for (int i = 0; i < 16; i += 5) b.put(i, 1f);
            dev.modding.legacyconnector.v1_7_10.client.RenderContext.readModelView(b);
            b.rewind();
            return MatrixBuffers.read(b); // a heap buffer: never JOML's Unsafe path, which reads at its raw address
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }
}
