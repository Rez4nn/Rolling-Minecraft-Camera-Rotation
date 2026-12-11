#ifndef CAMERAROLL_BUS_GLSL
#define CAMERAROLL_BUS_GLSL

#define CAMERAROLL_BUS_ROWS 2

bool cameraroll_is_writer(vec4 color) {
    return abs(color.r * 255.0 - 254.0) < 0.5 && color.a < 0.01;
}

float cameraroll_particle_state(vec4 color) {
    uvec2 bytes = uvec2(round(color.gb * 255.0));
    uint packed = (bytes.x << 8u) | bytes.y;
    return float(packed) / 65535.0;
}

vec3 cameraroll_pack_state(float state) {
    uint value = uint(round(clamp(state, 0.0, 1.0) * 65535.0));
    return vec3(float(value >> 8u), float(value & 255u), 0.0) / 255.0;
}

uint cameraroll_unpack_state(vec3 rgb) {
    uvec2 bytes = uvec2(round(rgb.rg * 255.0));
    return (bytes.x << 8u) | bytes.y;
}

#endif
