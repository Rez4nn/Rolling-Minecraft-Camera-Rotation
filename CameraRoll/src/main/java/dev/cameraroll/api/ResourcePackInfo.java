package dev.cameraroll.api;

import java.util.Optional;
import java.util.Set;

public record ResourcePackInfo(
    String provider,
    Optional<String> downloadUrl,
    Set<String> detectedPlugins
) {
    public ResourcePackInfo {
        downloadUrl = downloadUrl == null ? Optional.empty() : downloadUrl;
        detectedPlugins = Set.copyOf(detectedPlugins);
    }
}
