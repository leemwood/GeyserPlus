package dev.letsgoaway.geyserextras.spigot.regions;

import dev.letsgoaway.geyserextras.spigot.GeyserExtrasSpigot;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.geysermc.geyser.GeyserImpl;
import org.geysermc.geyser.api.GeyserApi;
import org.geysermc.geyser.api.event.EventRegistrar;
import org.geysermc.geyser.api.event.bedrock.SessionDefineNetworkChannelsEvent;
import org.geysermc.geyser.api.event.bedrock.SessionDisconnectEvent;
import org.geysermc.geyser.api.event.bedrock.SessionLoadResourcePacksEvent;
import org.geysermc.geyser.api.event.lifecycle.GeyserPostInitializeEvent;
import org.geysermc.geyser.api.event.lifecycle.GeyserPostReloadEvent;
import org.geysermc.geyser.api.event.lifecycle.GeyserPreReloadEvent;
import org.geysermc.geyser.api.pack.PackCodec;
import org.geysermc.geyser.api.pack.ResourcePack;
import org.geysermc.geyser.session.GeyserSession;
import org.geysermc.geyser.util.GeyserIntegratedPackUtil;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public final class BedrockRegions implements EventRegistrar {
    private final GeyserExtrasSpigot plugin;
    private final int half;
    private final Set<GeyserSession> packed = ConcurrentHashMap.newKeySet();
    private final Map<GeyserSession, RegionSession> sessions = new ConcurrentHashMap<>();
    private final RegionTranslations translations = new RegionTranslations(sessions);
    private RegionWorldManager world;
    private PaperRegionView view;
    private volatile ResourcePack pack;

    public BedrockRegions(GeyserExtrasSpigot plugin) {
        this.plugin = plugin;
        half = plugin.getPlatformConfig().getBedrockRegionHalfWidth();
        // Floodgate ships a separate PostOrder class. Let Geyser resolve its own default priority.
        var bus = GeyserApi.api().eventBus();
        bus.subscribe(this, GeyserPostInitializeEvent.class, event -> install());
        bus.subscribe(this, GeyserPreReloadEvent.class, event -> uninstall());
        bus.subscribe(this, GeyserPostReloadEvent.class, event -> install());
        bus.subscribe(this, SessionLoadResourcePacksEvent.class, this::loadPack);
        bus.subscribe(this, SessionDefineNetworkChannelsEvent.class, this::connect);
        bus.subscribe(this, SessionDisconnectEvent.class, event -> {
            packed.remove(event.connection());
            sessions.remove(event.connection());
        });
    }

    private void install() {
        try {
            Region.at(0, 0, half);
            view = new PaperRegionView();
            var file = plugin.getPluginFolder().resolve("cache/GeyserPlusRegions.mcpack");
            Files.createDirectories(file.getParent());
            try (var stream = plugin.getResource(file.getFileName().toString())) {
                if (stream == null) throw new IOException("Missing embedded region pack");
                Files.copy(stream, file, StandardCopyOption.REPLACE_EXISTING);
            }
            var resource = ResourcePack.create(PackCodec.path(file));
            translations.install();
            world = new RegionWorldManager((Plugin) GeyserImpl.getInstance().getBootstrap(), sessions);
            pack = resource;
            plugin.log("Experimental Bedrock regions enabled (half-width: " + half + ").");
        } catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError e) {
            uninstall();
            plugin.getLogger().log(Level.WARNING, "Bedrock regions unavailable; keeping native coordinates", e);
        }
    }

    private void loadPack(SessionLoadResourcePacksEvent event) {
        var resource = pack;
        if (resource == null || !(event instanceof GeyserIntegratedPackUtil integrated) || !integrated.isIntegratedPackActive()) return;
        try {
            event.register(resource);
            packed.add((GeyserSession) event.connection());
        } catch (RuntimeException e) {
            plugin.warn("Region pack registration failed; keeping native coordinates: " + e.getClass().getSimpleName());
        }
    }

    private void connect(SessionDefineNetworkChannelsEvent event) {
        if (event.state() != SessionDefineNetworkChannelsEvent.State.AUTHENTICATED) return;
        var session = (GeyserSession) event.connection();
        if (!packed.remove(session) || !session.integratedPackActive() || pack == null) return;
        var state = new RegionSession(session, half);
        state.outbound.register(event);
        sessions.put(session, state);
    }

    public void tick(GeyserSession session, Player player) {
        var state = sessions.get(session);
        if (state == null || !player.isOnline() || session.isClosed()) return;
        if (state.takeRefresh()) {
            try {
                view.resend(player);
            } catch (ReflectiveOperationException | RuntimeException e) {
                plugin.getLogger().log(Level.WARNING, "Unable to refresh Bedrock region", e);
                session.disconnect("Unable to refresh region. Please reconnect.");
                return;
            }
        }
        var pos = player.getLocation();
        int x = pos.getBlockX(), y = pos.getBlockY(), z = pos.getBlockZ();
        if (!state.needsTick(x, z)) return;
        session.ensureInEventLoop(() -> {
            if (sessions.get(session) == state) state.tick(x, y, z);
        });
    }

    private void uninstall() {
        pack = null;
        packed.clear();
        sessions.keySet().forEach(s -> {
            if (!s.isClosed()) s.disconnect("Region mapping stopped. Please reconnect.");
        });
        sessions.clear();
        translations.close();
        if (world != null) {
            try {
                world.restore();
            } catch (IllegalAccessException e) {
                plugin.warn("Could not restore Geyser world adapter: " + e.getMessage());
            }
            world = null;
        }
    }

    public void close() {
        GeyserApi.api().eventBus().unregisterAll(this);
        uninstall();
    }
}
