package dev.cameraroll;

import dev.cameraroll.api.ResourcePackInfo;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

final class ResourcePackManager {
    private static final Set<String> KNOWN_PACK_PLUGINS = Set.of(
        "Nexo", "Oraxen", "ItemsAdder", "BetterModel", "ModelEngine"
    );

    private final JavaPlugin plugin;

    ResourcePackManager(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    ResourcePackInfo info() {
        Set<String> detected = new LinkedHashSet<>();
        for (String name : KNOWN_PACK_PLUGINS) {
            if (plugin.getServer().getPluginManager().getPlugin(name) != null) {
                detected.add(name);
            }
        }

        Optional<String> nexoUrl = nexoUrl();
        if (isEnabled("Nexo")) {
            return new ResourcePackInfo("Nexo", nexoUrl, detected);
        }

        Optional<String> configuredUrl = configuredUrl();
        String provider = configuredUrl.isPresent() ? "CameraRoll config" : "None";
        return new ResourcePackInfo(provider, configuredUrl, detected);
    }

    boolean send(Player player) {
        if (isEnabled("Nexo") && invokeNexoSend(player)) {
            return true;
        }
        Optional<String> url = configuredUrl();
        if (url.isEmpty()) {
            return false;
        }
        player.setResourcePack(url.get());
        return true;
    }

    boolean sendLink(Player player) {
        Optional<String> url = info().downloadUrl();
        if (url.isEmpty()) {
            return false;
        }
        Component link = Component.text("Download the server resource pack", NamedTextColor.AQUA)
            .clickEvent(ClickEvent.openUrl(url.get()))
            .hoverEvent(Component.text(url.get(), NamedTextColor.GRAY));
        player.sendMessage(link);
        player.sendMessage(Component.text(url.get(), NamedTextColor.GRAY));
        return true;
    }

    private Optional<String> nexoUrl() {
        Plugin nexo = plugin.getServer().getPluginManager().getPlugin("Nexo");
        if (nexo == null || !nexo.isEnabled()) {
            return Optional.empty();
        }
        try {
            Object server = nexo.getClass().getMethod("packServer").invoke(nexo);
            if (server == null) {
                return Optional.empty();
            }
            Class<?> serverType = Class.forName(
                "com.nexomc.nexo.pack.server.NexoPackServer",
                true,
                nexo.getClass().getClassLoader()
            );
            Object value = serverType.getMethod("packUrl").invoke(server);
            return cleanUrl(value);
        } catch (ReflectiveOperationException exception) {
            plugin.getLogger().fine("Could not read Nexo's resource-pack URL: " + rootMessage(exception));
            return Optional.empty();
        }
    }

    private boolean invokeNexoSend(Player player) {
        Plugin nexo = plugin.getServer().getPluginManager().getPlugin("Nexo");
        if (nexo == null || !nexo.isEnabled()) {
            return false;
        }
        try {
            Class<?> nexoPack = Class.forName(
                "com.nexomc.nexo.api.NexoPack",
                true,
                nexo.getClass().getClassLoader()
            );
            Method sendPack = nexoPack.getMethod("sendPack", Player.class);
            sendPack.invoke(null, player);
            return true;
        } catch (ReflectiveOperationException exception) {
            plugin.getLogger().warning("Could not ask Nexo to send its resource pack: " + rootMessage(exception));
            return false;
        }
    }

    private Optional<String> configuredUrl() {
        return cleanUrl(plugin.getConfig().getString("resource-pack.url"));
    }

    private boolean isEnabled(String name) {
        Plugin candidate = plugin.getServer().getPluginManager().getPlugin(name);
        return candidate != null && candidate.isEnabled();
    }

    private static Optional<String> cleanUrl(Object value) {
        if (!(value instanceof String url)) {
            return Optional.empty();
        }
        String clean = url.trim();
        if (!clean.startsWith("https://") && !clean.startsWith("http://")) {
            return Optional.empty();
        }
        return Optional.of(clean);
    }

    private static String rootMessage(ReflectiveOperationException exception) {
        Throwable cause = exception instanceof InvocationTargetException && exception.getCause() != null
            ? exception.getCause()
            : exception;
        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
    }
}
