#version 330
#extension GL_ARB_separate_shader_objects : require

#include <cameraroll:overscan.glsl>

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:sample_lightmap.glsl>
#include <minecraft:globals.glsl>
#include <cameraroll:bus.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;
layout(location = 3) in ivec2 UV2;

uniform sampler2D Sampler2;

layout(location = 0) out float sphericalVertexDistance;
layout(location = 1) out float cylindricalVertexDistance;
layout(location = 2) out vec2 texCoord0;
layout(location = 3) out vec4 vertexColor;
layout(location = 4) out float busRow;
layout(location = 5) flat out float busState;

void main() {
    gl_Position = cameraroll_apply_overscan(ProjMat * ModelViewMat * vec4(Position, 1.0), ProjMat);

    sphericalVertexDistance = fog_spherical_distance(Position);
    cylindricalVertexDistance = fog_cylindrical_distance(Position);
    texCoord0 = UV0;
    vertexColor = Color * sample_lightmap(Sampler2, UV2);

    busRow = -1.0;
    busState = 0.0;
    if (cameraroll_is_writer(Color)) {
        int i = gl_VertexIndex % 4;
        vec2 pixel = vec2(i == 1 || i == 2 ? 1.0 : 0.0, i >= 2 ? float(CAMERAROLL_BUS_ROWS) : 0.0);
        gl_Position = vec4(-1.0 + 2.0 * pixel / ScreenSize, 0.999, 1.0);
        busRow = pixel.y;
        busState = cameraroll_particle_state(Color);
    }
}
