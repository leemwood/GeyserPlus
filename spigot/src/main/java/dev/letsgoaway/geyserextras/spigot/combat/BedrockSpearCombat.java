package dev.letsgoaway.geyserextras.spigot.combat;

import io.netty.channel.Channel;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;

/** Optional backend service. The disabled path registers no listener, packet handler, or task. */
public final class BedrockSpearCombat implements Listener, AutoCloseable {
    private static final String HANDLER = "geyserplus_bedrock_spear";
    private final JavaPlugin plugin;
    private final PaperSpearAccess access;
    private final SpearAttackGuard guard = new SpearAttackGuard();
    private final Map<UUID, State> players = new HashMap<>();
    private volatile boolean active = true;
    private long tick;

    private static final class State {
        final Player player;
        final Object handle;
        final Channel channel;
        final AtomicBoolean jabPending = new AtomicBoolean();
        final BedrockSpearRules.Cooldowns cooldowns = new BedrockSpearRules.Cooldowns();
        Object originalContacts, suppressedContacts;

        State(Player player, Object handle, Channel channel) {
            this.player = player;
            this.handle = handle;
            this.channel = channel;
        }
    }

    public BedrockSpearCombat(JavaPlugin plugin) throws ReflectiveOperationException {
        this.plugin = plugin;
        this.access = new PaperSpearAccess(guard);
    }

    @SuppressWarnings("unchecked")
    public void start() throws ReflectiveOperationException {
        guard.register(plugin);
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        Class<? extends Event> endTick = (Class<? extends Event>) Class.forName("com.destroystokyo.paper.event.server.ServerTickEndEvent");
        plugin.getServer().getPluginManager().registerEvent(endTick, this, EventPriority.NORMAL,
                (listener, event) -> tick(), plugin);
        for (Player player : Bukkit.getOnlinePlayers()) attach(player);
        plugin.getLogger().warning("Experimental Bedrock spear combat enabled for all players on this Paper backend.");
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        try { attach(event.getPlayer()); }
        catch (ReflectiveOperationException | RuntimeException error) { fail(error); }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        State state = players.remove(event.getPlayer().getUniqueId());
        if (state != null) detach(state);
    }

    private void attach(Player player) throws ReflectiveOperationException {
        Object handle = access.handle(player);
        State state = new State(player, handle, access.channel(handle));
        State previous = players.put(player.getUniqueId(), state);
        if (previous != null) detach(previous);
        state.channel.eventLoop().submit(() -> {
            if (!active || !state.channel.isActive()) return;
            if (state.channel.pipeline().get(HANDLER) != null) state.channel.pipeline().remove(HANDLER);
            state.channel.pipeline().addBefore("packet_handler", HANDLER, new ChannelDuplexHandler() {
                @Override
                public void channelRead(ChannelHandlerContext context, Object message) throws Exception {
                    if (active && access.isJabPacket(message)) {
                        if (state.jabPending.compareAndSet(false, true)) {
                            Bukkit.getScheduler().runTask(plugin, () -> {
                                state.jabPending.set(false);
                                if (!active || players.get(player.getUniqueId()) != state || !player.isOnline()) return;
                                try { jab(state, message); }
                                catch (ReflectiveOperationException | RuntimeException error) { fail(error); }
                            });
                        }
                        return;
                    }
                    super.channelRead(context, message);
                }
            });
        }).addListener(future -> {
            if (!future.isSuccess() && active && plugin.isEnabled()) {
                Bukkit.getScheduler().runTask(plugin, () -> fail(new IllegalStateException("Could not install spear packet handler", future.cause())));
            }
        });
    }

    private void jab(State state, Object packet) throws ReflectiveOperationException {
        Player player = state.player;
        BedrockSpearRules.Tier tier = BedrockSpearRules.Tier.of(player.getInventory().getItemInMainHand().getType().name());
        if (tier == null) {
            access.vanillaJab(state.handle, packet);
            return;
        }
        if (!access.canAttack(state.handle) || player.isDead() || player.isSleeping() || player.getGameMode() == GameMode.SPECTATOR) return;
        if (state.cooldowns.tryJab(tick, tier)) access.jab(state.handle);
    }

    private void tick() {
        if (!active) return;
        tick++;
        try {
            for (State state : new ArrayList<>(players.values())) {
                state.cooldowns.prune(tick);
                Object item = access.chargingItem(state.handle);
                boolean mainHand = item != null && access.usingMainHand(state.handle);
                BedrockSpearRules.Tier tier = item == null ? null : BedrockSpearRules.Tier.of((mainHand
                        ? state.player.getInventory().getItemInMainHand() : state.player.getInventory().getItemInOffHand()).getType().name());
                if (tier == null || state.player.isDead() || state.player.getGameMode() == GameMode.SPECTATOR) {
                    restore(state);
                    continue;
                }
                Object contacts = access.recentContacts.get(state.handle);
                if (contacts != state.suppressedContacts) {
                    if (contacts == null) continue;
                    state.originalContacts = contacts;
                    state.suppressedContacts = access.suppressVanillaCharge(state.handle, contacts);
                    access.recentContacts.set(state.handle, state.suppressedContacts);
                }
                charge(state, tier);
            }
        } catch (ReflectiveOperationException | RuntimeException error) {
            fail(error);
        }
    }

    private void charge(State state, BedrockSpearRules.Tier tier) throws ReflectiveOperationException {
        int ticksUsed = access.chargeTicks(state.handle);
        if (ticksUsed < tier.delay) return;
        var hits = access.targets(state.handle);
        if (hits == null) return;
        double speed = access.projectedSpeed(state.handle, state.handle);
        var affected = new ArrayList<Object>();
        for (Object hit : hits) {
            Object target = access.target(hit);
            UUID targetId = access.bukkit(target).getUniqueId();
            if (!state.cooldowns.canContact(targetId, tick)) continue;
            var effect = BedrockSpearRules.charge(tier, ticksUsed, speed, access.projectedSpeed(state.handle, target));
            if (!effect.hasEffect()) continue;
            if (access.charge(state.handle, target, effect)) {
                state.cooldowns.recordContact(targetId, tick);
                affected.add(target);
            }
        }
        access.chargeFeedback(state.handle, affected);
    }

    private void restore(State state) throws ReflectiveOperationException {
        if (state.suppressedContacts != null && access.recentContacts.get(state.handle) == state.suppressedContacts) {
            access.recentContacts.set(state.handle, state.originalContacts);
        }
        state.suppressedContacts = null;
        state.originalContacts = null;
    }

    private void detach(State state) {
        try { restore(state); }
        catch (ReflectiveOperationException error) { plugin.getLogger().log(Level.WARNING, "Could not restore native spear contacts", error); }
        state.channel.eventLoop().execute(() -> {
            if (state.channel.pipeline().get(HANDLER) != null) state.channel.pipeline().remove(HANDLER);
        });
    }

    private void fail(Exception error) {
        Throwable cause = error instanceof InvocationTargetException && error.getCause() != null ? error.getCause() : error;
        plugin.getLogger().log(Level.SEVERE, "Experimental Bedrock spear combat stopped; restoring native combat", cause);
        close();
    }

    @Override
    public void close() {
        active = false;
        HandlerList.unregisterAll(this);
        HandlerList.unregisterAll(guard);
        for (State state : players.values()) detach(state);
        players.clear();
    }
}
