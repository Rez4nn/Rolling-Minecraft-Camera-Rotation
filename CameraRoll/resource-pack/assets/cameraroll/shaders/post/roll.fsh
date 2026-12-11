#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:globals.glsl>
#include <cameraroll:bus.glsl>
#include <cameraroll:overscan.glsl>

uniform sampler2D MainSampler;
uniform sampler2D StateSampler;

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

vec3 sampleMain(vec2 uv) {
    vec2 safeUv = clamp(uv, vec2(0.0), vec2(1.0));
    safeUv.x = max(safeUv.x, 1.5 / ScreenSize.x);
    return texture(MainSampler, safeUv).rgb;
}

void main() {
    uint packed = cameraroll_unpack_state(texelFetch(StateSampler, ivec2(0, 0), 0).rgb);
    float turns = float(packed >> 2u) / 16384.0;
    float angle = turns * 6.28318530718;
    float c = cos(angle);
    float s = sin(angle);

    float aspect = ScreenSize.x / ScreenSize.y;
    float sx = aspect / max(abs(c) * aspect + abs(s), 0.0001);
    float sy = 1.0 / max(abs(s) * aspect + abs(c), 0.0001);
    float scale = CAMERAROLL_OVERSCAN * min(sx, sy);

    vec2 p = (texCoord - 0.5) * vec2(aspect, 1.0) * scale;
    vec2 source = vec2(c * p.x + s * p.y, -s * p.x + c * p.y);
    vec2 uv = source / vec2(aspect, 1.0) + 0.5;

    fragColor = vec4(sampleMain(uv), 1.0);
}
