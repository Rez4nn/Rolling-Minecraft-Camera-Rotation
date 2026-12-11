package dev.cameraroll;

import dev.cameraroll.api.RollViewMode;
import org.bukkit.Color;

final class CameraRollCodec {
    static final int MARKER_RED = 254;
    static final int ANGLE_STEPS = 16384;

    private CameraRollCodec() {}

    static int encode(double degrees, RollViewMode viewMode) {
        if (!Double.isFinite(degrees)) {
            throw new IllegalArgumentException("degrees must be finite");
        }
        double normalized = ((degrees % 360.0) + 360.0) % 360.0;
        int angle = ((int) Math.round(normalized / 360.0 * ANGLE_STEPS)) & (ANGLE_STEPS - 1);
        int mode = switch (viewMode) {
            case CROP -> 1;
            case WIDE, WIDE_BLUR -> 2;
        };
        return (angle << 2) | mode;
    }

    static Color particleColor(double degrees, RollViewMode viewMode) {
        int packed = encode(degrees, viewMode);
        return Color.fromARGB(0, MARKER_RED, packed >>> 8, packed & 0xff);
    }

    static double decodeDegrees(int packed) {
        return (packed >>> 2) * 360.0 / ANGLE_STEPS;
    }
}
