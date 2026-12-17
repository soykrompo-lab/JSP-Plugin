package dev.jpc;

import com.google.common.collect.ImmutableMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;

import java.util.UUID;

/**
 * Todo el codigo que toca clases internas (NMS) esta SOLO en este archivo.
 * Si Mojang/Paper renombran algo en 26.3, el compilador te dira la linea exacta
 * y solo tendras que tocar este archivo.
 */
public final class FakePlayerNms {

    private FakePlayerNms() {}

    /** Conexion falsa: descarta todos los paquetes que se le envian. */
    private static final class FakeConnection extends Connection {
        FakeConnection() {
            super(PacketFlow.SERVERBOUND);
        }

        @Override
        public void send(Packet<?> packet) {
            // se descarta
        }

        @Override
        public void send(Packet<?> packet, ChannelFutureListener listener) {
            // se descarta
        }

        @Override
        public void send(Packet<?> packet, ChannelFutureListener listener, boolean flush) {
            // se descarta
        }
    }

    /** Crea un jugador falso totalmente conectado (cuenta en /list, en el online-players, etc). */
    public static Player spawn(String name, String skinValue, String skinSignature, UUID uuid, Location loc) {
        MinecraftServer server = ((CraftServer) Bukkit.getServer()).getServer();
        ServerLevel level = ((CraftWorld) loc.getWorld()).getHandle();

        PropertyMap props = (skinValue == null)
                ? new PropertyMap(ImmutableMultimap.of())
                : new PropertyMap(ImmutableMultimap.of("textures", new Property("textures", skinValue, skinSignature)));
        GameProfile profile = new GameProfile(uuid, name, props);

        ServerPlayer sp = new ServerPlayer(server, level, profile, ClientInformation.createDefault());

        FakeConnection connection = new FakeConnection();
        new EmbeddedChannel(connection); // deja el canal "activo"

        server.getPlayerList().placeNewPlayer(connection, sp, CommonListenerCookie.createInitial(profile, false));

        Player bukkit = sp.getBukkitEntity();
        bukkit.teleport(loc);
        return bukkit;
    }

    /** Desconecta y elimina al jugador falso. */
    public static void remove(Player body) {
        ServerPlayer sp = ((CraftPlayer) body).getHandle();
        MinecraftServer server = ((CraftServer) Bukkit.getServer()).getServer();
        server.getPlayerList().remove(sp);
    }

    /**
     * Los jugadores falsos no estan en la lista de conexiones del servidor, asi que nadie
     * llama a su tick "de conexion" (gravedad, comida, regeneracion...). Lo hacemos nosotros.
     */
    public static void tick(Player body) {
        ((CraftPlayer) body).getHandle().doTick();
    }
}
