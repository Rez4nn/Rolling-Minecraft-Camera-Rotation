package dev.cameraroll.api;

import java.time.Duration;
import org.bukkit.entity.Player;

public interface CameraRollApi {
    void setRoll(Player player, double degrees);

    void setRoll(Player player, double degrees, RollViewMode viewMode);

    void setRoll(Player player, double degrees, Duration duration);

    void setRoll(Player player, double degrees, Duration duration, RollViewMode viewMode);

    void animateRoll(Player player, double degrees, Duration duration, Easing easing);

    void animateRoll(Player player, double degrees, Duration duration, Easing easing, RollViewMode viewMode);

    void reset(Player player);

    void reset(Player player, Duration duration);

    double getRoll(Player player);

    RollViewMode getViewMode(Player player);

    void applyPostEffect(Player player);

    void refreshPostEffect(Player player);

    void removePostEffect(Player player);

    void resetPostEffects(Player player);

    boolean hasPostEffect(Player player);

    boolean isWideFovAvailable();

    ResourcePackInfo getResourcePackInfo();

    boolean sendResourcePack(Player player);

    boolean sendResourcePackLink(Player player);
}
