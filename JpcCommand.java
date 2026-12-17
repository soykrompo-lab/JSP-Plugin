package dev.jpc;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;

public final class JpcCommand implements CommandExecutor, TabCompleter {

    private final BodyManager bodies;

    public JpcCommand(BodyManager bodies) {
        this.bodies = bodies;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage(Component.text("Solo un jugador puede usar este comando.", NamedTextColor.RED));
            return true;
        }
        if (!p.isOp()) {
            p.sendMessage(Component.text("Solo los OP pueden usar este comando.", NamedTextColor.RED));
            return true;
        }
        if (args.length != 1) {
            p.sendMessage(Component.text("Uso: /jpc <transform|rewind>", NamedTextColor.YELLOW));
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "transform" -> {
                if (bodies.isGhost(p)) {
                    p.sendMessage(Component.text("Ya estas transformado. Usa /jpc rewind para volver.", NamedTextColor.RED));
                    return true;
                }
                bodies.transform(p);
                p.sendMessage(Component.text("Transformado: ahora eres invisible y tu cuerpo se queda aqui, AFK.", NamedTextColor.GREEN));
            }
            case "rewind" -> {
                if (!bodies.isGhost(p)) {
                    p.sendMessage(Component.text("No estas transformado.", NamedTextColor.RED));
                    return true;
                }
                bodies.rewind(p);
                p.sendMessage(Component.text("Has vuelto a tu cuerpo.", NamedTextColor.GREEN));
            }
            default -> p.sendMessage(Component.text("Uso: /jpc <transform|rewind>", NamedTextColor.YELLOW));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (!sender.isOp() || args.length != 1) return List.of();
        String prefix = args[0].toLowerCase();
        return List.of("transform", "rewind").stream().filter(s -> s.startsWith(prefix)).toList();
    }
}
