package dev.jpc;

import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

public final class JpcPlugin extends JavaPlugin {

    private BodyManager bodies;

    @Override
    public void onEnable() {
        bodies = new BodyManager(this);
        bodies.load();

        Bukkit.getPluginManager().registerEvents(new JpcListener(this, bodies), this);

        JpcCommand command = new JpcCommand(bodies);
        getCommand("jpc").setExecutor(command);
        getCommand("jpc").setTabCompleter(command);

        // Recrea los cuerpos guardados cuando el servidor ya esta listo
        Bukkit.getScheduler().runTask(this, bodies::respawnAll);
        // Tick de los cuerpos falsos
        Bukkit.getScheduler().runTaskTimer(this, bodies::tick, 1L, 1L);
    }

    @Override
    public void onDisable() {
        if (bodies != null) bodies.shutdown();
    }
}
