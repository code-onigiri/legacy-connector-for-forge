#version 150

// Vanilla's glint fragment shader in a colour. 1.12.2 drew a grey glint texture tinted 0x8040CC; 1.21's texture has that tint baked in, so the
// vertex colour (the colour a coremod answered instead of 0x8040CC) replaces it channel by channel.

#moj_import <fog.glsl>

uniform sampler2D Sampler0;

uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform float GlintAlpha;

in float vertexDistance;
in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

const vec3 LEGACY_GLINT = vec3(128.0, 64.0, 204.0) / 255.0;

void main() {
    vec4 color = texture(Sampler0, texCoord0) * ColorModulator;
    if (color.a < 0.1) {
        discard;
    }
    color.rgb *= vertexColor.rgb / LEGACY_GLINT;
    float fade = linear_fog_fade(vertexDistance, FogStart, FogEnd) * GlintAlpha;
    fragColor = vec4(color.rgb * fade, color.a);
}
