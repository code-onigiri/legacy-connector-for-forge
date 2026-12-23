#version 150

// Fixed-function stand-in for legacy geometry drawn with texture coordinates for units 1 and 2 (a mod's own vertex format): GL 1.x's texture
// environment over units 0 to 2. Each unit whose texturing is on combines its texture with the result of the units before it (unit 0: the vertex
// colour) by its mode: modulate, replace, decal, blend, add, or combine with its own functions, sources and operands (GL_COMBINE, GL 1.3). Clip
// planes, the alpha test and fog as in legacy_ff.fsh; no overlay or lightmap (the format uses those coordinate sets for textures). The vertex stage
// is generated per vertex format (FixedFunctionSource, FixedFunctionPrograms); the environment comes from the legacy GL calls (TexEnv1165).

#moj_import <fog.glsl>

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;
uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
// x: alpha comparison (GL function - GL_NEVER), y: reference
uniform vec4 LegacyAlpha;
// x: fog mode (0 none, 1 frame fog, 2 frame fog fading to nothing, 3 linear, 4 exp, 5 exp2), y: start, z: end, w: density
uniform vec4 LegacyFog;
uniform vec4 LegacyFogColor;
uniform float LegacyFogDistance;
// per unit: x mode (0 modulate, 1 replace, 2 decal, 3 blend, 4 add, 5 combine), y rgb function, z alpha function (0 replace, 1 modulate, 2 add,
// 3 add signed, 4 interpolate, 5 subtract, 6 dot3 rgb, 7 dot3 rgba), w 1 when the unit textures
uniform vec4 LegacyEnv0;
uniform vec4 LegacyEnv1;
uniform vec4 LegacyEnv2;
// per unit: xyz the combine arguments (source * 4 + operand; sources 0 texture, 1 constant, 2 primary colour, 3 previous, 4 + n unit n;
// operands 0 colour, 1 one minus colour, 2 alpha, 3 one minus alpha), w the scale
uniform vec4 LegacyEnvRgb0;
uniform vec4 LegacyEnvRgb1;
uniform vec4 LegacyEnvRgb2;
uniform vec4 LegacyEnvAlpha0;
uniform vec4 LegacyEnvAlpha1;
uniform vec4 LegacyEnvAlpha2;
// per unit: the constant colour (GL_TEXTURE_ENV_COLOR)
uniform vec4 LegacyEnvColor0;
uniform vec4 LegacyEnvColor1;
uniform vec4 LegacyEnvColor2;

in float vertexDistance;
in float eyeDepth;
in vec4 vertexColor;
in vec4 texProj;
in vec4 texProj1;
in vec4 texProj2;
in vec4 clipA;
in vec2 clipB;

out vec4 fragColor;

vec4 t0;
vec4 t1;
vec4 t2;
vec4 primary;

bool alphaPasses(float a) {
    int f = int(LegacyAlpha.x + 0.5);
    float r = LegacyAlpha.y;
    if (f == 7) return true;
    if (f == 0) return false;
    if (f == 1) return a < r;
    if (f == 2) return abs(a - r) < 0.5 / 255.0;
    if (f == 3) return a <= r;
    if (f == 4) return a > r;
    if (f == 5) return abs(a - r) >= 0.5 / 255.0;
    return a >= r;
}

vec4 source(int s, vec4 tex, vec4 previous, vec4 constant) {
    if (s == 0) return tex;
    if (s == 1) return constant;
    if (s == 2) return primary;
    if (s == 3) return previous;
    if (s == 4) return t0;
    if (s == 5) return t1;
    return t2;
}

vec3 argRgb(float code, vec4 tex, vec4 previous, vec4 constant) {
    int c = int(code + 0.5);
    vec4 v = source(c / 4, tex, previous, constant);
    int op = c - 4 * (c / 4);
    if (op == 0) return v.rgb;
    if (op == 1) return vec3(1.0) - v.rgb;
    if (op == 2) return vec3(v.a);
    return vec3(1.0 - v.a);
}

float argAlpha(float code, vec4 tex, vec4 previous, vec4 constant) {
    int c = int(code + 0.5);
    vec4 v = source(c / 4, tex, previous, constant);
    int op = c - 4 * (c / 4);
    return op == 1 || op == 3 ? 1.0 - v.a : v.a;
}

vec3 combineRgb(int f, vec3 a0, vec3 a1, vec3 a2) {
    if (f == 0) return a0;
    if (f == 1) return a0 * a1;
    if (f == 2) return a0 + a1;
    if (f == 3) return a0 + a1 - 0.5;
    if (f == 4) return a0 * a2 + a1 * (vec3(1.0) - a2);
    if (f == 5) return a0 - a1;
    return vec3(4.0 * dot(a0 - 0.5, a1 - 0.5));
}

float combineAlpha(int f, float a0, float a1, float a2) {
    if (f == 0) return a0;
    if (f == 1) return a0 * a1;
    if (f == 2) return a0 + a1;
    if (f == 3) return a0 + a1 - 0.5;
    if (f == 4) return a0 * a2 + a1 * (1.0 - a2);
    if (f == 5) return a0 - a1;
    return a0 * a1;
}

vec4 unit(vec4 env, vec4 rgb, vec4 alpha, vec4 constant, vec4 tex, vec4 previous) {
    if (env.w < 0.5) return previous;
    int mode = int(env.x + 0.5);
    if (mode == 0) return previous * tex;
    if (mode == 1) return tex;
    if (mode == 2) return vec4(mix(previous.rgb, tex.rgb, tex.a), previous.a);
    if (mode == 3) return vec4(mix(previous.rgb, constant.rgb, tex.rgb), previous.a * tex.a);
    if (mode == 4) return vec4(min(previous.rgb + tex.rgb, vec3(1.0)), previous.a * tex.a);
    int fr = int(env.y + 0.5);
    vec3 c = clamp(combineRgb(fr, argRgb(rgb.x, tex, previous, constant), argRgb(rgb.y, tex, previous, constant),
            argRgb(rgb.z, tex, previous, constant)) * rgb.w, 0.0, 1.0);
    float a;
    if (fr == 7) a = c.r; // GL_DOT3_RGBA: the dot product in alpha too
    else a = clamp(combineAlpha(int(env.z + 0.5), argAlpha(alpha.x, tex, previous, constant), argAlpha(alpha.y, tex, previous, constant),
            argAlpha(alpha.z, tex, previous, constant)) * alpha.w, 0.0, 1.0);
    return vec4(c, a);
}

void main() {
    if (any(lessThan(clipA, vec4(0.0))) || any(lessThan(clipB, vec2(0.0)))) discard;
    primary = vertexColor * ColorModulator;
    t0 = texture(Sampler0, texProj.xy / texProj.w);
    t1 = texture(Sampler1, texProj1.xy / texProj1.w);
    t2 = texture(Sampler2, texProj2.xy / texProj2.w);
    vec4 color = unit(LegacyEnv0, LegacyEnvRgb0, LegacyEnvAlpha0, LegacyEnvColor0, t0, primary);
    color = unit(LegacyEnv1, LegacyEnvRgb1, LegacyEnvAlpha1, LegacyEnvColor1, t1, color);
    color = unit(LegacyEnv2, LegacyEnvRgb2, LegacyEnvAlpha2, LegacyEnvColor2, t2, color);
    if (!alphaPasses(color.a)) discard;
    int mode = int(LegacyFog.x + 0.5);
    if (mode == 1) {
        color = linear_fog(color, vertexDistance, FogStart, FogEnd, FogColor);
    } else if (mode == 2) {
        color *= linear_fog_fade(vertexDistance, FogStart, FogEnd);
    } else if (mode >= 3) {
        float z = LegacyFogDistance > 0.5 ? vertexDistance : eyeDepth;
        float f;
        if (mode == 3) f = LegacyFog.z == LegacyFog.y ? 1.0 : (LegacyFog.z - z) / (LegacyFog.z - LegacyFog.y);
        else if (mode == 4) f = exp(-LegacyFog.w * z);
        else f = exp(-(LegacyFog.w * z) * (LegacyFog.w * z));
        color.rgb = mix(LegacyFogColor.rgb, color.rgb, clamp(f, 0.0, 1.0));
    }
    fragColor = color;
}
