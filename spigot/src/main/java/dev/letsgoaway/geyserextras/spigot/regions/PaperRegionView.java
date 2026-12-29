package dev.letsgoaway.geyserextras.spigot.regions;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Set;
import java.util.function.Consumer;

/** Rebuild only this viewer's already-sent terrain and tracked entities, on the Paper thread. */
final class PaperRegionView {
    private final Method handle, sentChunks, level, loadedChunk, sendChunk, chunkSource, forEachTracked,
            trackedEntity, pairingData, send;
    private final Field connection, chunkMap, serverEntity;

    PaperRegionView() throws ReflectiveOperationException {
        if (!Bukkit.getBukkitVersion().matches("26\\.4\\.1(?:\\.build\\..*|-.*)?")) {
            throw new IllegalStateException("requires Paper 26.4.1; found " + Bukkit.getBukkitVersion());
        }
        Class<?> craft = Class.forName("org.bukkit.craftbukkit.entity.CraftPlayer");
        handle = craft.getMethod("getHandle");
        sentChunks = craft.getMethod("getSentChunkKeys");
        Class<?> player = handle.getReturnType();
        connection = player.getField("connection");
        level = player.getMethod("level");
        Class<?> world = level.getReturnType();
        loadedChunk = world.getMethod("getChunkIfLoaded", int.class, int.class);
        sendChunk = Class.forName("net.minecraft.server.network.PlayerChunkSender").getMethod("sendChunk",
                connection.getType(), world, loadedChunk.getReturnType());
        chunkSource = world.getMethod("getChunkSource");
        chunkMap = chunkSource.getReturnType().getField("chunkMap");
        forEachTracked = chunkMap.getType().getMethod("forEachEntityTrackedBy", player, Consumer.class);
        trackedEntity = Class.forName("net.minecraft.world.entity.Entity").getMethod("moonrise$getTrackedEntity");
        serverEntity = trackedEntity.getReturnType().getField("serverEntity");
        pairingData = serverEntity.getType().getMethod("sendPairingData", player, Consumer.class);
        send = connection.getType().getMethod("send", Class.forName("net.minecraft.network.protocol.Packet"));
    }

    @SuppressWarnings("unchecked")
    void resend(Player player) throws ReflectiveOperationException {
        var viewer = handle.invoke(player);
        var listener = connection.get(viewer);
        var world = level.invoke(viewer);
        for (long key : (Set<Long>) sentChunks.invoke(player)) {
            var chunk = loadedChunk.invoke(world, (int) key, (int) (key >> 32));
            if (chunk != null) sendChunk.invoke(null, listener, world, chunk);
        }
        Consumer<Object> packets = packet -> {
            try {
                send.invoke(listener, packet);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        };
        Consumer<Object> entities = entity -> {
            try {
                var tracked = trackedEntity.invoke(entity);
                if (tracked != null && entity != viewer) pairingData.invoke(serverEntity.get(tracked), viewer, packets);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        };
        forEachTracked.invoke(chunkMap.get(chunkSource.invoke(world)), viewer, entities);
    }
}
