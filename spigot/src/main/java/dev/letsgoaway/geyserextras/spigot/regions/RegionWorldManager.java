package dev.letsgoaway.geyserextras.spigot.regions;

import org.bukkit.block.Block;
import org.bukkit.plugin.Plugin;
import org.cloudburstmc.math.vector.Vector3i;
import org.geysermc.geyser.level.WorldManager;
import org.geysermc.geyser.platform.spigot.world.manager.GeyserSpigotWorldManager;
import org.geysermc.geyser.session.GeyserSession;
import org.geysermc.mcprotocollib.protocol.data.game.entity.player.GameMode;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/** Geyser's Spigot adapter bypasses the chunk cache for collisions and interactions. */
final class RegionWorldManager extends GeyserSpigotWorldManager {
    private final Map<GeyserSession, RegionSession> sessions;
    private final Plugin bootstrap;
    private final Field field;
    private final GeyserSpigotWorldManager delegate;

    RegionWorldManager(Plugin bootstrap, Map<GeyserSession, RegionSession> sessions) throws ReflectiveOperationException {
        super(bootstrap);
        this.bootstrap = bootstrap;
        this.sessions = sessions;
        field = bootstrap.getClass().getDeclaredField("geyserWorldManager");
        field.setAccessible(true);
        delegate = (GeyserSpigotWorldManager) field.get(bootstrap);
        if (delegate == null || !delegate.hasOwnChunkCache()) throw new IllegalStateException("Missing Spigot world adapter");
        // getGlobalJavaRegistries() is final. Share the native manager's frozen registry cache.
        var cache = WorldManager.class.getDeclaredField("globalRegistryCache");
        cache.setAccessible(true);
        cache.set(this, delegate.getGlobalJavaRegistries());
        field.set(bootstrap, this);
    }

    void restore() throws IllegalAccessException {
        if (field.get(bootstrap) == this) field.set(bootstrap, delegate);
    }

    private Region region(GeyserSession session) {
        var state = sessions.get(session);
        return state == null ? Region.HOME : state.region;
    }

    @Override
    public int getBlockAt(GeyserSession session, int x, int y, int z) {
        var offset = region(session);
        return delegate.getBlockAt(session, x + offset.x(), y, z + offset.z());
    }

    @Override
    public CompletableFuture<Integer> getBlockAtAsync(GeyserSession session, int x, int y, int z) {
        var offset = region(session);
        return delegate.getBlockAtAsync(session, x + offset.x(), y, z + offset.z());
    }

    @Override
    public void getDecoratedPotData(GeyserSession session, Vector3i pos, Consumer<Map<String, String>> apply) {
        delegate.getDecoratedPotData(session, region(session).real(pos), apply);
    }

    @Override public int getBlockNetworkId(Block block) { return delegate.getBlockNetworkId(block); }
    @Override public boolean isLegacy() { return delegate.isLegacy(); }
    @Override public GameMode getDefaultGameMode(GeyserSession session) { return delegate.getDefaultGameMode(session); }
    @Override public String[] getBiomeIdentifiers(boolean withTags) { return delegate.getBiomeIdentifiers(withTags); }
}
