package dev.cameraroll;

import dev.cameraroll.api.CameraRollApi;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

public final class CameraRollPlugin extends JavaPlugin {
    private CameraRollService service;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getConfig().options().copyDefaults(true);
        saveConfig();
        ResourcePackManager resourcePacks = new ResourcePackManager(this);
        service = new CameraRollService(this, resourcePacks);
        getServer().getServicesManager().register(CameraRollApi.class, service, this, ServicePriority.Normal);

        CameraRollCommand command = new CameraRollCommand(this, service);
        getCommand("cameraroll").setExecutor(command);
        getCommand("cameraroll").setTabCompleter(command);
        if (getConfig().getBoolean("examples.elytra-barrel-roll.enabled", false)) {
            getServer().getPluginManager().registerEvents(new ElytraBarrelRollExample(this, service), this);
            getLogger().info("Elytra barrel-roll example enabled. Use swap-hands while gliding.");
        }
        getLogger().info("CameraRoll enabled. Resource-pack provider: "
            + resourcePacks.info().provider() + ".");
    }

    @Override
    public void onDisable() {
        getServer().getServicesManager().unregisterAll(this);
        if (service != null) {
            service.close();
        }
    }
}
