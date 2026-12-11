package dev.cameraroll.api;

import org.bukkit.Bukkit;

public final class CameraRoll {
    private CameraRoll() {}

    public static CameraRollApi api() {
        CameraRollApi api = Bukkit.getServicesManager().load(CameraRollApi.class);
        if (api == null) {
            throw new IllegalStateException("CameraRoll is not enabled");
        }
        return api;
    }
}
