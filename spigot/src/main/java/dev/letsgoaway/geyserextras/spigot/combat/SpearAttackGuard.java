package dev.letsgoaway.geyserextras.spigot.combat;

import org.bukkit.entity.Entity;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayDeque;
import java.util.Deque;

/** Native spear code can still knock back/dismount after a damage event is cancelled. Respect that cancellation. */
final class SpearAttackGuard implements Listener {
    private record Attempt(Entity attacker, Entity target, boolean[] cancelled) { }
    private final Deque<Attempt> attempts = new ArrayDeque<>();

    @FunctionalInterface
    interface Attack { boolean run() throws ReflectiveOperationException; }

    boolean attack(Entity attacker, Entity target, Attack action) throws ReflectiveOperationException {
        Attempt attempt = new Attempt(attacker, target, new boolean[1]);
        attempts.push(attempt);
        try { return action.run() && !attempt.cancelled[0]; }
        finally { attempts.pop(); }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void damage(EntityDamageByEntityEvent event) {
        Attempt attempt = attempts.peek();
        if (attempt != null && event.isCancelled() && event.getDamager().equals(attempt.attacker)
                && event.getEntity().equals(attempt.target)) attempt.cancelled[0] = true;
    }

    @SuppressWarnings("unchecked")
    void register(JavaPlugin plugin) throws ReflectiveOperationException {
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        for (String name : new String[]{"org.bukkit.event.entity.EntityKnockbackByEntityEvent", "org.bukkit.event.entity.EntityDismountEvent"}) {
            Class<? extends Event> eventType = (Class<? extends Event>) Class.forName(name);
            var getEntity = eventType.getMethod("getEntity");
            plugin.getServer().getPluginManager().registerEvent(eventType, this, EventPriority.HIGHEST, (listener, event) -> {
                Attempt attempt = attempts.peek();
                if (attempt == null || !attempt.cancelled[0]) return;
                try {
                    if (getEntity.invoke(event).equals(attempt.target)) ((Cancellable) event).setCancelled(true);
                } catch (ReflectiveOperationException error) { throw new org.bukkit.event.EventException(error); }
            }, plugin);
        }
    }
}
