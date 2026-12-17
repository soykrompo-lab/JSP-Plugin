package dev.jpc;

import com.destroystokyo.paper.profile.ProfileProperty;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Maneja las sesiones: cada OP transformado tiene
 *  - un CUERPO: jugador falso conectado, quieto (AFK), que sigue ahi aunque el OP se desconecte.
 *  - un FANTASMA: el propio OP, invisible y oculto del tab, que es quien se mueve.
 */
public final class BodyManager {

    /** Datos de una sesion. Todo lo necesario para recrear el cuerpo tras un reinicio. */
    static final class Session {
        final UUID owner;
        final UUID bodyUuid;
        final String name;
        final String skinValue;
        final String skinSignature;
        Location loc;
        ItemStack[] inventory;
        double health;
        int food;
        int level;
        float exp;
        GameMode mode;
        Player body; // null si el cuerpo no esta spawneado

        Session(UUID owner, UUID bodyUuid, String name, String skinValue, String skinSignature) {
            this.owner = owner;
            this.bodyUuid = bodyUuid;
            this.name = name;
            this.skinValue = skinValue;
            this.skinSignature = skinSignature;
        }
    }

    private final JpcPlugin plugin;
    private final File file;
    private final Map<UUID, Session> sessions = new HashMap<>();   // por UUID del OP
    private final Set<UUID> bodyUuids = new HashSet<>();           // UUIDs de cuerpos falsos

    public BodyManager(JpcPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "data.yml");
    }

    // ------------------------------------------------------------------ consultas

    public boolean isBody(Player p) {
        return bodyUuids.contains(p.getUniqueId());
    }

    public boolean isGhost(Player p) {
        return sessions.containsKey(p.getUniqueId());
    }

    public Iterable<Session> sessions() {
        return sessions.values();
    }

    // ------------------------------------------------------------------ transform / rewind

    public void transform(Player op) {
        String skinValue = null;
        String skinSignature = null;
        for (ProfileProperty prop : op.getPlayerProfile().getProperties()) {
            if (prop.getName().equals("textures")) {
                skinValue = prop.getValue();
                skinSignature = prop.getSignature();
            }
        }

        Session s = new Session(op.getUniqueId(), UUID.randomUUID(), op.getName(), skinValue, skinSignature);
        s.loc = op.getLocation().clone();
        s.inventory = cloneItems(op.getInventory().getContents());
        s.health = op.getHealth();
        s.food = op.getFoodLevel();
        s.level = op.getLevel();
        s.exp = op.getExp();
        s.mode = op.getGameMode();

        sessions.put(op.getUniqueId(), s);
        spawnBody(s);
        applyGhost(op);
        save();
    }

    public void rewind(Player op) {
        Session s = sessions.remove(op.getUniqueId());
        if (s == null) return;

        Location back = (s.body != null) ? s.body.getLocation() : s.loc;
        removeGhost(op);
        despawnBody(s);
        op.teleport(back);
        save();
    }

    // ------------------------------------------------------------------ cuerpo

    private void spawnBody(Session s) {
        bodyUuids.add(s.bodyUuid); // ANTES de spawnear: asi el listener silencia el mensaje de "se unio"
        Player body = FakePlayerNms.spawn(s.name, s.skinValue, s.skinSignature, s.bodyUuid, s.loc);
        s.body = body;

        body.getInventory().setContents(cloneItems(s.inventory));
        body.setGameMode(s.mode);
        body.setHealth(Math.min(s.health, body.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue()));
        body.setFoodLevel(s.food);
        body.setLevel(s.level);
        body.setExp(s.exp);
        body.setInvulnerable(true); // el cuerpo no puede morir (evita duplicar items / perder al OP)
    }

    private void despawnBody(Session s) {
        if (s.body != null) {
            FakePlayerNms.remove(s.body);
            s.body = null;
        }
        bodyUuids.remove(s.bodyUuid);
    }

    // ------------------------------------------------------------------ fantasma

    public void applyGhost(Player op) {
        op.setInvisible(true);
        op.setCollidable(false);
        op.setInvulnerable(true);
        op.setCanPickupItems(false);
        op.setSleepingIgnored(true);
        op.setAffectsSpawning(false);
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (other != op && !isBody(other)) {
                other.hidePlayer(plugin, op); // oculta la entidad Y la quita del tab
            }
        }
    }

    public void removeGhost(Player op) {
        op.setInvisible(false);
        op.setCollidable(true);
        op.setInvulnerable(false);
        op.setCanPickupItems(true);
        op.setSleepingIgnored(false);
        op.setAffectsSpawning(true);
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (other != op) {
                other.showPlayer(plugin, op);
            }
        }
    }

    /** Un jugador acaba de entrar: que no vea a los fantasmas (ni en el mundo ni en el tab). */
    public void hideGhostsFrom(Player joiner) {
        for (Session s : sessions.values()) {
            Player ghost = Bukkit.getPlayer(s.owner);
            if (ghost != null && ghost != joiner) {
                joiner.hidePlayer(plugin, ghost);
            }
        }
    }

    // ------------------------------------------------------------------ ciclo de vida

    public void tick() {
        for (Session s : sessions.values()) {
            if (s.body != null) FakePlayerNms.tick(s.body);
        }
    }

    /** Al arrancar el servidor: vuelve a crear los cuerpos guardados. */
    public void respawnAll() {
        for (Session s : sessions.values()) {
            if (s.body == null) spawnBody(s);
        }
    }

    /** Al apagar: guarda el estado actual de los cuerpos y los desconecta limpiamente. */
    public void shutdown() {
        for (Session s : sessions.values()) {
            if (s.body != null) {
                s.loc = s.body.getLocation();
                s.inventory = cloneItems(s.body.getInventory().getContents());
                s.health = s.body.getHealth();
                s.food = s.body.getFoodLevel();
                s.level = s.body.getLevel();
                s.exp = s.body.getExp();
            }
        }
        save();
        for (Session s : sessions.values()) despawnBody(s);
    }

    // ------------------------------------------------------------------ persistencia

    public void save() {
        YamlConfiguration yml = new YamlConfiguration();
        for (Session s : sessions.values()) {
            ConfigurationSection c = yml.createSection("sessions." + s.owner);
            c.set("body-uuid", s.bodyUuid.toString());
            c.set("name", s.name);
            c.set("skin-value", s.skinValue);
            c.set("skin-signature", s.skinSignature);
            c.set("location", s.loc);
            c.set("inventory", java.util.Arrays.asList(s.inventory));
            c.set("health", s.health);
            c.set("food", s.food);
            c.set("level", s.level);
            c.set("exp", (double) s.exp);
            c.set("mode", s.mode.name());
        }
        try {
            plugin.getDataFolder().mkdirs();
            yml.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("No se pudo guardar data.yml: " + e.getMessage());
        }
    }

    public void load() {
        if (!file.exists()) return;
        YamlConfiguration yml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = yml.getConfigurationSection("sessions");
        if (root == null) return;

        for (String key : root.getKeys(false)) {
            ConfigurationSection c = root.getConfigurationSection(key);
            if (c == null) continue;
            Session s = new Session(
                    UUID.fromString(key),
                    UUID.fromString(c.getString("body-uuid")),
                    c.getString("name"),
                    c.getString("skin-value"),
                    c.getString("skin-signature"));
            s.loc = c.getLocation("location");
            List<?> inv = c.getList("inventory");
            s.inventory = (inv == null) ? new ItemStack[0] : inv.toArray(new ItemStack[0]);
            s.health = c.getDouble("health", 20.0);
            s.food = c.getInt("food", 20);
            s.level = c.getInt("level", 0);
            s.exp = (float) c.getDouble("exp", 0.0);
            s.mode = GameMode.valueOf(c.getString("mode", "SURVIVAL"));
            if (s.loc != null) sessions.put(s.owner, s);
        }
    }

    private static ItemStack[] cloneItems(ItemStack[] src) {
        ItemStack[] out = new ItemStack[src.length];
        for (int i = 0; i < src.length; i++) {
            out[i] = (src[i] == null) ? null : src[i].clone();
        }
        return out;
    }
}
