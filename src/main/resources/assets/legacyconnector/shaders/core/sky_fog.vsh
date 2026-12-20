#version 150

// Legacy sky geometry drawn with GL_FOG on (1.7.10's upper sky plane and below-horizon disc): vertex colour, fogged by the
// eye distance as the fixed-function fog was. The legacy rotation is already in Position, so the distance is spherical.

in vec3 Position;
in vec4 Color;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out float vertexDistance;
out vec4 vertexColor;

void main() {
    vec4 eye = ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * eye;
    vertexDistance = length(eye.xyz);
    vertexColor = Color;
}
