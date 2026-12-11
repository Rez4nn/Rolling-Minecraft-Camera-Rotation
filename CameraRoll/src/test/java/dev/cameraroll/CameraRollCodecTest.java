package dev.cameraroll;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.cameraroll.api.RollViewMode;
import org.junit.jupiter.api.Test;

class CameraRollCodecTest {
    @Test
    void wrapsAnglesAndPreservesViewMode() {
        int negativeQuarter = CameraRollCodec.encode(-90.0, RollViewMode.CROP);
        int positiveThreeQuarters = CameraRollCodec.encode(270.0, RollViewMode.CROP);
        assertEquals(positiveThreeQuarters, negativeQuarter);
        assertEquals(1, negativeQuarter & 3);
        assertEquals(2, CameraRollCodec.encode(270.0, RollViewMode.WIDE) & 3);
        assertEquals(2, CameraRollCodec.encode(270.0, RollViewMode.WIDE_BLUR) & 3);
    }

    @Test
    void roundTripsWithinOneEncodingStep() {
        for (double angle : new double[] {0.0, 12.34, 90.0, 179.99, 359.9}) {
            int encoded = CameraRollCodec.encode(angle, RollViewMode.CROP);
            double decoded = CameraRollCodec.decodeDegrees(encoded);
            assertEquals(angle, decoded, 360.0 / CameraRollCodec.ANGLE_STEPS);
        }
    }

    @Test
    void wideFovIsNeutralAtHalfTurns() {
        assertEquals(1.0, ClientFovController.fovMultiplier(0.0), 0.0001);
        assertEquals(1.0, ClientFovController.fovMultiplier(180.0), 0.0001);
        assertEquals(1.0, ClientFovController.fovMultiplier(360.0), 0.0001);
    }

    @Test
    void wideFovExpandsForRotatedFrames() {
        double quarterTurn = ClientFovController.fovMultiplier(90.0);
        assertEquals(quarterTurn, ClientFovController.fovMultiplier(270.0), 0.0001);
        org.junit.jupiter.api.Assertions.assertTrue(quarterTurn > 1.4);
        org.junit.jupiter.api.Assertions.assertTrue(ClientFovController.fovMultiplier(45.0) > quarterTurn);
    }
}
