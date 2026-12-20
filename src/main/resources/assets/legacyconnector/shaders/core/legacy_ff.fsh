#version 150

// Fixed-function stand-in for legacy geometry (1.7.10 / 1.12.2 GL state, 1.16 render type state) the core shaders cannot draw as the legacy
// game did: the alpha test with any comparison and reference (or none), GL fog (none, the frame's fog, or linear / exp / exp2 fog with the
// legacy parameters), projective texture coordinates divided per fragment, and user clip planes. Texture, vertex colour, overlay and
// lightmap combine as in the vanilla entity shaders; the lightmap is sampled per fragment, as GL 1.x's lightmap texture unit did. The vertex stage is generated per vertex format (FixedFunctionSource, FixedFunctionPrograms).

#moj_import <fog.glsl>

uniform sampler2D Sampler0;
uniform sampler2D Sampler2;
uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
// x: alpha comparison (GL function - GL_NEVER), y: reference, z: 1 when textured
uniform vec4 LegacyAlpha;
// x: fog mode (0 none, 1 frame fog, 2 frame fog fading to nothing, 3 linear, 4 exp, 5 exp2), y: start, z: end, w: density
uniform vec4 LegacyFog;
uniform vec4 LegacyFogColor;
// the distance modes 3-5 fog by: 0 the eye depth (GL's eye-plane distance), 1 the frame's fog distance (FogShape, as the core shaders and
// NVIDIA's eye-radial fog distance that 1.16 asked for)
uniform float LegacyFogDistance;

in float vertexDistance;
in float eyeDepth;
in vec4 vertexColor;
// the lightmap texture coordinate (GL 1.x's lightmap texture matrix applied); negative: no lightmap
in vec2 lightMapUV;
in vec4 overlayColor;
in vec4 texProj;
// signed distances to the legacy clip planes (glClipPlane): GL dropped what lies on the negative side
in vec4 clipA;
in vec2 clipB;

out vec4 fragColor;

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

void main() {
    if (any(lessThan(clipA, vec4(0.0))) || any(lessThan(clipB, vec2(0.0)))) discard;
    vec4 color = vertexColor * ColorModulator;
    if (LegacyAlpha.z > 0.5) color *= texture(Sampler0, texProj.xy / texProj.w);
    color.rgb = mix(overlayColor.rgb, color.rgb, overlayColor.a);
    if (lightMapUV.x >= 0.0) color *= texture(Sampler2, clamp(lightMapUV, vec2(0.5 / 16.0), vec2(15.5 / 16.0)));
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
