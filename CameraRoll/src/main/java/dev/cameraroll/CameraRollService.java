package dev.cameraroll;

import dev.cameraroll.api.CameraRollApi;
import dev.cameraroll.api.Easing;
import dev.cameraroll.api.ResourcePackInfo;
import dev.cameraroll.api.RollViewMode;
import java.time.Duration;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.kyori.adventure.key.Key;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

final class CameraRollService implements CameraRollApi, AutoCloseable, Listener {
    private static final int RESET_TRANSMIT_TICKS = 8;
    private static final int FOV_LEAD_TICKS = 3;
    private static final Key CAMERA_ROLL_EFFECT = Key.key("cameraroll", "roll");

    private final Map<UUID, RollState> states = new HashMap<>();
    private final Plugin plugin;
    private final ResourcePackManager resourcePacks;
    private final ClientFovController clientFov;
    private final BukkitTask task;
    private long tick;

    CameraRollService(Plugin plugin, ResourcePackManager resourcePacks) {
        this.plugin = plugin;
        this.resourcePacks = resourcePacks;
        this.clientFov = new ClientFovController(plugin);
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        plugin.getServer().getOnlinePlayers().forEach(this::refreshPostEffect);
        this.task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        plugin.getServer().getScheduler().runTask(plugin, () -> refreshPostEffect(event.getPlayer()));
    }

    @EventHandler
    public void onResourcePackStatus(PlayerResourcePackStatusEvent event) {
        if (event.getStatus() == PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED) {
            refreshPostEffect(event.getPlayer());
        }
    }

    @Override
    public void setRoll(Player player, double degrees) {
        setRoll(player, degrees, RollViewMode.CROP);
    }

    @Override
    public void setRoll(Player player, double degrees, RollViewMode viewMode) {
        validate(player, degrees);
        Objects.requireNonNull(viewMode, "viewMode");
        ensurePostEffect(player);
        RollState state = new RollState(degrees, viewMode);
        if (isZero(degrees)) {
            state.removeAtTick = tick + RESET_TRANSMIT_TICKS;
        }
        states.put(player.getUniqueId(), state);
        clientFov.update(player, degrees, viewMode != RollViewMode.CROP);
        transmit(player, state);
    }

    @Override
    public void setRoll(Player player, double degrees, Duration duration) {
        setRoll(player, degrees, duration, RollViewMode.CROP);
    }

    @Override
    public void setRoll(Player player, double degrees, Duration duration, RollViewMode viewMode) {
        Objects.requireNonNull(duration, "duration");
        if (duration.isZero()) {
            setRoll(player, degrees, viewMode);
            return;
        }
        if (duration.isNegative()) {
            throw new IllegalArgumentException("duration must not be negative");
        }
        animateRoll(player, degrees, duration, Easing.EASE_IN_OUT_CUBIC, viewMode);
    }

    @Override
    public void animateRoll(Player player, double degrees, Duration duration, Easing easing) {
        animateRoll(player, degrees, duration, easing, RollViewMode.CROP);
    }

    @Override
    public void animateRoll(
        Player player,
        double degrees,
        Duration duration,
        Easing easing,
        RollViewMode viewMode
    ) {
        validate(player, degrees);
        Objects.requireNonNull(viewMode, "viewMode");
        ensurePostEffect(player);
        Objects.requireNonNull(duration, "duration");
        Objects.requireNonNull(easing, "easing");
        long durationTicks = Math.max(0L, (duration.toMillis() + 49L) / 50L);
        if (durationTicks == 0L) {
            setRoll(player, degrees, viewMode);
            return;
        }

        RollState previous = states.get(player.getUniqueId());
        double start = previous == null ? 0.0 : previous.valueAt(tick);
        RollState state = new RollState(start, viewMode);
        state.animation = new Animation(start, degrees, tick, durationTicks, easing);
        state.removeAfterAnimation = isZero(degrees);
        states.put(player.getUniqueId(), state);
        updateWideFov(player, state);
    }

    @Override
    public void reset(Player player, Duration duration) {
        RollState current = states.get(player.getUniqueId());
        RollViewMode viewMode = current == null ? RollViewMode.CROP : current.viewMode;
        animateRoll(player, 0.0, duration, Easing.EASE_IN_OUT_CUBIC, viewMode);
    }

    @Override
    public void reset(Player player) {
        RollState current = states.get(Objects.requireNonNull(player, "player").getUniqueId());
        RollViewMode viewMode = current == null ? RollViewMode.CROP : current.viewMode;
        setRoll(player, 0.0, viewMode);
    }

    @Override
    public double getRoll(Player player) {
        RollState state = states.get(Objects.requireNonNull(player, "player").getUniqueId());
        return state == null ? 0.0 : state.valueAt(tick);
    }

    @Override
    public RollViewMode getViewMode(Player player) {
        RollState state = states.get(Objects.requireNonNull(player, "player").getUniqueId());
        return state == null ? RollViewMode.CROP : state.viewMode;
    }

    @Override
    public void applyPostEffect(Player player) {
        Objects.requireNonNull(player, "player");
        ensurePostEffect(player);
    }

    @Override
    public void refreshPostEffect(Player player) {
        Objects.requireNonNull(player, "player");
        player.postEffects().remove(CAMERA_ROLL_EFFECT);
        player.postEffects().add(CAMERA_ROLL_EFFECT);
        player.postEffects().update();
    }

    @Override
    public void removePostEffect(Player player) {
        Objects.requireNonNull(player, "player");
        if (player.postEffects().remove(CAMERA_ROLL_EFFECT)) {
            player.postEffects().update();
        }
    }

    @Override
    public void resetPostEffects(Player player) {
        Objects.requireNonNull(player, "player");
        states.remove(player.getUniqueId());
        clientFov.restore(player);
        removePostEffect(player);
    }

    @Override
    public boolean hasPostEffect(Player player) {
        return Objects.requireNonNull(player, "player").postEffects().values().contains(CAMERA_ROLL_EFFECT);
    }

    @Override
    public boolean isWideFovAvailable() {
        return clientFov.isAvailable();
    }

    @Override
    public ResourcePackInfo getResourcePackInfo() {
        return resourcePacks.info();
    }

    @Override
    public boolean sendResourcePack(Player player) {
        return resourcePacks.send(Objects.requireNonNull(player, "player"));
    }

    @Override
    public boolean sendResourcePackLink(Player player) {
        return resourcePacks.sendLink(Objects.requireNonNull(player, "player"));
    }

    private void tick() {
        tick++;
        Iterator<Map.Entry<UUID, RollState>> iterator = states.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, RollState> entry = iterator.next();
            Player player = org.bukkit.Bukkit.getPlayer(entry.getKey());
            if (player == null || !player.isOnline()) {
                clientFov.forget(entry.getKey());
                iterator.remove();
                continue;
            }

            RollState state = entry.getValue();
            state.current = state.valueAt(tick);
            if (state.animation != null && state.animation.completeAt(tick)) {
                state.current = state.animation.target;
                state.animation = null;
                if (state.removeAfterAnimation) {
                    state.removeAtTick = tick + RESET_TRANSMIT_TICKS;
                }
            }
            updateWideFov(player, state);
            transmit(player, state);
            if (state.removeAtTick >= 0 && tick >= state.removeAtTick) {
                clientFov.restore(player);
                iterator.remove();
            }
        }
    }

    private static void transmit(Player player, RollState state) {
        Location marker = player.getEyeLocation();
        marker.add(marker.getDirection().multiply(0.5));
        player.spawnParticle(
            Particle.ENTITY_EFFECT,
            marker,
            1,
            0.0, 0.0, 0.0,
            0.0,
            CameraRollCodec.particleColor(state.current, state.viewMode),
            true
        );
    }

    private void updateWideFov(Player player, RollState state) {
        if (state.viewMode == RollViewMode.CROP) {
            clientFov.updateMultiplier(player, 1.0);
            return;
        }
        double multiplier = 1.0;
        for (int ahead = 0; ahead <= FOV_LEAD_TICKS; ahead++) {
            multiplier = Math.max(multiplier, ClientFovController.fovMultiplier(state.valueAt(tick + ahead)));
        }
        clientFov.updateMultiplier(player, multiplier);
    }

    private static void ensurePostEffect(Player player) {
        if (player.postEffects().add(CAMERA_ROLL_EFFECT)) {
            player.postEffects().update();
        }
    }

    private void validate(Player player, double degrees) {
        Objects.requireNonNull(player, "player");
        if (!Double.isFinite(degrees)) {
            throw new IllegalArgumentException("degrees must be finite");
        }
    }

    private static boolean isZero(double degrees) {
        double normalized = ((degrees % 360.0) + 360.0) % 360.0;
        return normalized < 0.0001 || normalized > 359.9999;
    }

    @Override
    public void close() {
        task.cancel();
        states.clear();
        plugin.getServer().getOnlinePlayers().forEach(player -> {
            clientFov.restore(player);
            removePostEffect(player);
        });
    }

    private static final class RollState {
        private double current;
        private final RollViewMode viewMode;
        private Animation animation;
        private boolean removeAfterAnimation;
        private long removeAtTick = -1L;

        private RollState(double current, RollViewMode viewMode) {
            this.current = current;
            this.viewMode = viewMode;
        }

        private double valueAt(long now) {
            return animation == null ? current : animation.valueAt(now);
        }
    }

    private record Animation(double start, double target, long startTick, long durationTicks, Easing easing) {
        private double valueAt(long now) {
            double progress = Math.clamp((double) (now - startTick) / durationTicks, 0.0, 1.0);
            return start + (target - start) * easing.apply(progress);
        }

        private boolean completeAt(long now) {
            return now - startTick >= durationTicks;
        }
    }
}
