#ifndef CAMERAROLL_OVERSCAN_GLSL
#define CAMERAROLL_OVERSCAN_GLSL

const float CAMERAROLL_OVERSCAN = 1.0;

vec4 cameraroll_apply_overscan(vec4 clipPosition, mat4 projection) {
    if (projection[2][3] != 0.0) {
        clipPosition.xy *= CAMERAROLL_OVERSCAN;
    }
    return clipPosition;
}

#endif
