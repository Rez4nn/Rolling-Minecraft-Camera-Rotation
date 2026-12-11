package dev.cameraroll;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

final class ClientFovController {
    private static final double REFERENCE_FOV_RADIANS = Math.toRadians(70.0);
    private static final double ASPECT_RATIO = 16.0 / 9.0;

    private final Map<UUID, Double> sentMultipliers = new HashMap<>();
    private final Plugin plugin;
    private final Method getHandle;
    private final Method getEntityId;
    private final Method getAttribute;
    private final Method setBaseValue;
    private final Method sendPacket;
    private final Field connection;
    private final Object movementSpeed;
    private final Constructor<?> attributeInstance;
    private final Constructor<?> updateAttributesPacket;
    private boolean operational;
    private boolean warned;

    ClientFovController(Plugin plugin) {
        this.plugin = plugin;

        Method foundGetHandle = null;
        Method foundGetEntityId = null;
        Method foundGetAttribute = null;
        Method foundSetBaseValue = null;
        Method foundSendPacket = null;
        Field foundConnection = null;
        Object foundMovementSpeed = null;
        Constructor<?> foundAttributeInstance = null;
        Constructor<?> foundPacket = null;
        boolean ready = false;

        try {
            ClassLoader loader = plugin.getClass().getClassLoader();
            Class<?> craftPlayer = Class.forName("org.bukkit.craftbukkit.entity.CraftPlayer", true, loader);
            Class<?> entity = Class.forName("net.minecraft.world.entity.Entity", true, loader);
            Class<?> livingEntity = Class.forName("net.minecraft.world.entity.LivingEntity", true, loader);
            Class<?> serverPlayer = Class.forName("net.minecraft.server.level.ServerPlayer", true, loader);
            Class<?> listener = Class.forName("net.minecraft.server.network.ServerCommonPacketListenerImpl", true, loader);
            Class<?> packet = Class.forName("net.minecraft.network.protocol.Packet", true, loader);
            Class<?> updatePacket = Class.forName(
                "net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket",
                true,
                loader
            );
            Class<?> holder = Class.forName("net.minecraft.core.Holder", true, loader);
            Class<?> nmsAttributeInstance = Class.forName(
                "net.minecraft.world.entity.ai.attributes.AttributeInstance",
                true,
                loader
            );
            Class<?> attributes = Class.forName(
                "net.minecraft.world.entity.ai.attributes.Attributes",
                true,
                loader
            );

            foundGetHandle = craftPlayer.getMethod("getHandle");
            foundGetEntityId = entity.getMethod("getId");
            foundGetAttribute = livingEntity.getMethod("getAttribute", holder);
            foundSetBaseValue = nmsAttributeInstance.getMethod("setBaseValue", double.class);
            foundConnection = serverPlayer.getField("connection");
            foundSendPacket = listener.getMethod("send", packet);
            foundMovementSpeed = attributes.getField("MOVEMENT_SPEED").get(null);
            foundAttributeInstance = nmsAttributeInstance.getConstructor(holder, Consumer.class);
            foundPacket = updatePacket.getConstructor(int.class, Collection.class);
            ready = true;
        } catch (ReflectiveOperationException exception) {
            plugin.getLogger().warning("Real wide-angle capture is unavailable: " + message(exception));
        }

        getHandle = foundGetHandle;
        getEntityId = foundGetEntityId;
        getAttribute = foundGetAttribute;
        setBaseValue = foundSetBaseValue;
        sendPacket = foundSendPacket;
        connection = foundConnection;
        movementSpeed = foundMovementSpeed;
        attributeInstance = foundAttributeInstance;
        updateAttributesPacket = foundPacket;
        operational = ready;
    }

    boolean isAvailable() {
        return operational;
    }

    void update(Player player, double degrees, boolean wide) {
        updateMultiplier(player, wide ? fovMultiplier(degrees) : 1.0);
    }

    void updateMultiplier(Player player, double multiplier) {
        Double previous = sentMultipliers.get(player.getUniqueId());
        if (previous != null && Math.abs(previous - multiplier) < 0.002) {
            return;
        }
        if (multiplier < 1.002) {
            restore(player);
            return;
        }
        if (sendMultiplier(player, multiplier)) {
            sentMultipliers.put(player.getUniqueId(), multiplier);
        }
    }

    void restore(Player player) {
        if (sentMultipliers.remove(player.getUniqueId()) == null || !operational) {
            return;
        }
        try {
            Object handle = getHandle.invoke(player);
            Object realAttribute = getAttribute.invoke(handle, movementSpeed);
            send(handle, List.of(realAttribute));
        } catch (ReflectiveOperationException exception) {
            fail(exception);
        }
    }

    void forget(Player player) {
        sentMultipliers.remove(player.getUniqueId());
    }

    void forget(UUID playerId) {
        sentMultipliers.remove(playerId);
    }

    static double fovMultiplier(double degrees) {
        double radians = Math.toRadians(degrees);
        double c = Math.abs(Math.cos(radians));
        double s = Math.abs(Math.sin(radians));
        double sx = ASPECT_RATIO / Math.max(c * ASPECT_RATIO + s, 0.0001);
        double sy = 1.0 / Math.max(s * ASPECT_RATIO + c, 0.0001);
        double projectionScale = 1.0 / Math.min(sx, sy);
        double halfFov = REFERENCE_FOV_RADIANS * 0.5;
        double expandedFov = 2.0 * Math.atan(Math.tan(halfFov) * projectionScale);
        double multiplier = expandedFov / REFERENCE_FOV_RADIANS;
        return 1.0 + (multiplier - 1.0) * 1.08;
    }

    private boolean sendMultiplier(Player player, double multiplier) {
        if (!operational) {
            return false;
        }
        AttributeInstance speed = player.getAttribute(Attribute.MOVEMENT_SPEED);
        if (speed == null) {
            return false;
        }

        double walkingSpeed = Math.max(Math.abs(player.getWalkSpeed()) * 0.5, 0.001);
        double currentFov = (speed.getValue() / walkingSpeed + 1.0) * 0.5;
        double clientSpeed = walkingSpeed * (2.0 * currentFov * multiplier - 1.0);

        try {
            Object handle = getHandle.invoke(player);
            Consumer<Object> ignored = value -> {};
            Object fakeAttribute = attributeInstance.newInstance(movementSpeed, ignored);
            setBaseValue.invoke(fakeAttribute, clientSpeed);
            send(handle, List.of(fakeAttribute));
            return true;
        } catch (ReflectiveOperationException exception) {
            fail(exception);
            return false;
        }
    }

    private void send(Object handle, Collection<?> attributes) throws ReflectiveOperationException {
        int entityId = (int) getEntityId.invoke(handle);
        Object packet = updateAttributesPacket.newInstance(entityId, attributes);
        Object playerConnection = connection.get(handle);
        sendPacket.invoke(playerConnection, packet);
    }

    private void fail(ReflectiveOperationException exception) {
        operational = false;
        sentMultipliers.clear();
        if (!warned) {
            warned = true;
            plugin.getLogger().warning("Real wide-angle capture stopped working: " + message(exception));
        }
    }

    private static String message(ReflectiveOperationException exception) {
        Throwable cause = exception.getCause() == null ? exception : exception.getCause();
        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
    }
}
