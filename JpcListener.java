package dev.jpc;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import net.kyori.adventure.text.Component;

public final class JpcListener implements Listener {

    private final JpcPlugin plugin;
    private final BodyManager bodies;

    public JpcListener(JpcPlugin plugin, BodyManager bodies) {
        this.plugin = plugin;
        this.bodies = bodies;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();

        // El cuerpo falso se "conecta" sin anunciarlo
        if (bodies.isBody(p)) {
            e.joinMessage(null);
            return;
        }

        // Nadie nuevo debe ver a los fantasmas
        bodies.hideGhostsFrom(p);

        // Un OP que se desconecto estando transformado sigue siendo fantasma
        if (bodies.isGhost(p)) {
            e.joinMessage(null);
            if (p.isOp()) {
                bodies.applyGhost(p);
                p.sendMessage(Component.text("Sigues transformado. Usa /jpc rewind para volver a tu cuerpo."));
            } else {
                // Le quitaron el OP mientras estaba fuera: lo devolvemos a su cuerpo
                bodies.rewind(p);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        if (bodies.isBody(p) || bodies.isGhost(p)) {
            e.quitMessage(null);
        }
    }
}
