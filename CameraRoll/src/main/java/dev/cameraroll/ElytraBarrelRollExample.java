package dev.cameraroll;

import dev.cameraroll.api.CameraRollApi;
import dev.cameraroll.api.Easing;
import dev.cameraroll.api.RollViewMode;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.plugin.Plugin;

final class ElytraBarrelRollExample implements Listener {
    private final Map<UUID, Long> cooldowns = new HashMap<>();
    private final CameraRollApi cameraRoll;
    private final Duration duration;
    private final long cooldownMillis;
    private final double degrees;
    private final RollViewMode viewMode;
    private final boolean invertDirection;

    ElytraBarrelRollExample(Plugin plugin, CameraRollApi cameraRoll) {
        this.cameraRoll = cameraRoll;
        ConfigurationSection config = plugin.getConfig().getConfigurationSection(
            "examples.elytra-barrel-roll"
        );
        long durationTicks = Math.clamp(config.getLong("duration-ticks", 18L), 1L, 72_000L);
        long cooldownTicks = Math.clamp(config.getLong("cooldown-ticks", 24L), durationTicks, 72_000L);
        duration = Duration.ofMillis(durationTicks * 50L);
        cooldownMillis = cooldownTicks * 50L;
        double configuredDegrees = Math.abs(config.getDouble("degrees", 360.0));
        degrees = Double.isFinite(configuredDegrees) ? Math.max(1.0, configuredDegrees) : 360.0;
        viewMode = parseViewMode(config.getString("view-mode", "wide"));
        invertDirection = config.getBoolean("invert-strafe-direction", false);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        if (!player.isGliding()) {
            return;
        }

        event.setCancelled(true);
        long now = System.currentTimeMillis();
        if (cooldowns.getOrDefault(player.getUniqueId(), 0L) > now) {
            return;
        }

        cooldowns.put(player.getUniqueId(), now + cooldownMillis);

        double direction = player.getSidewaysMovement() < -0.05F ? -1.0 : 1.0;
        if (invertDirection) {
            direction = -direction;
        }
        double target = cameraRoll.getRoll(player) + degrees * direction;
        cameraRoll.animateRoll(player, target, duration, Easing.EASE_IN_OUT_CUBIC, viewMode);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        cooldowns.remove(event.getPlayer().getUniqueId());
    }

    private static RollViewMode parseViewMode(String value) {
        return value != null && value.equalsIgnoreCase("crop")
            ? RollViewMode.CROP
            : RollViewMode.WIDE;
    }
}
