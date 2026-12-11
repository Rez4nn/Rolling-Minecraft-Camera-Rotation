#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D MainSampler;
uniform sampler2D HistorySampler;

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    vec3 marker = round(texelFetch(MainSampler, ivec2(0, 0), 0).rgb * 255.0);
    fragColor = marker == vec3(255.0, 0.0, 255.0)
        ? vec4(texelFetch(MainSampler, ivec2(0, 1), 0).rgb, 1.0)
        : texelFetch(HistorySampler, ivec2(0, 0), 0);
}
