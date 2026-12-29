package dev.letsgoaway.geyserextras.spigot.combat;

import io.netty.channel.Channel;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/** Version-gated Mojang-mapped Paper bridge. No NMS or modern Paper classes are linked on older servers. */
final class PaperSpearAccess {
    private final SpearAttackGuard guard;
    private final Class<?> entity = type("world.entity.Entity");
    private final Class<?> living = type("world.entity.LivingEntity");
    private final Class<?> nativePlayer = type("world.entity.player.Player");
    private final Class<?> stack = type("world.item.ItemStack");
    private final Class<?> slot = type("world.entity.EquipmentSlot");
    private final Class<?> hand = type("world.InteractionHand");
    private final Class<?> kinetic = type("world.item.component.KineticWeapon");
    private final Class<?> piercing = type("world.item.component.PiercingWeapon");
    private final Class<?> actionPacket = type("network.protocol.game.ServerboundPlayerActionPacket");
    private final Method handle, channelAction, getAction, useItem, mainItem, isUsing, usedHand, handSlot,
            ticksUsing, getComponent, motion, look, dot, hits, right, hitEntity, canHit, stab,
            attributeValue, onAttack, postPiercing, attackAnimation, swing, makeSound, makeHitSound,
            level, gameTime, broadcast, remember, stabbedCount, trigger, eye, scale, add, isCreative, bukkitEntity, immobile, clientLoaded;
    private final Field playerConnection, networkConnection, channelField, dragonParent, ticker;
    final Field recentContacts;
    private final Object attackDamage, kineticComponent, piercingComponent, mainSlot, mainHand, collider,
            spearTrigger;

    PaperSpearAccess(SpearAttackGuard guard) throws ReflectiveOperationException {
        this.guard = guard;
        if (!Bukkit.getBukkitVersion().matches("26\\.(?:3|4(?:\\.1)?)(?:\\.build\\..*|-.*)?")) {
            throw new IllegalStateException("requires Paper 26.3, 26.4 or 26.4.1; found " + Bukkit.getBukkitVersion());
        }
        Class.forName("com.destroystokyo.paper.event.server.ServerTickEndEvent");
        Class<?> craftPlayer = Class.forName(Bukkit.getServer().getClass().getPackageName() + ".entity.CraftPlayer");
        handle = craftPlayer.getMethod("getHandle");
        playerConnection = type("server.level.ServerPlayer").getField("connection");
        networkConnection = type("server.network.ServerCommonPacketListenerImpl").getField("connection");
        channelField = type("network.Connection").getField("channel");
        channelAction = type("server.network.ServerGamePacketListenerImpl").getMethod("handlePlayerAction", actionPacket);
        clientLoaded = type("server.network.ServerGamePacketListenerImpl").getMethod("hasClientLoaded");
        immobile = type("server.level.ServerPlayer").getMethod("isImmobile");
        getAction = actionPacket.getMethod("getAction");
        useItem = living.getMethod("getUseItem");
        mainItem = living.getMethod("getMainHandItem");
        isUsing = living.getMethod("isUsingItem");
        usedHand = living.getMethod("getUsedItemHand");
        handSlot = hand.getMethod("asEquipmentSlot");
        ticksUsing = living.getMethod("getTicksUsingItem");
        getComponent = stack.getMethod("get", type("core.component.DataComponentType"));
        kineticComponent = type("core.component.DataComponents").getField("KINETIC_WEAPON").get(null);
        piercingComponent = type("core.component.DataComponents").getField("PIERCING_WEAPON").get(null);
        motion = kinetic.getMethod("getMotion", entity);
        look = entity.getMethod("getLookAngle");
        Class<?> vec = type("world.phys.Vec3");
        dot = vec.getMethod("dot", vec);
        eye = entity.getMethod("getEyePosition");
        scale = vec.getMethod("scale", double.class);
        add = vec.getMethod("add", vec);
        isCreative = nativePlayer.getMethod("isCreative");
        bukkitEntity = entity.getMethod("getBukkitEntity");
        Class<?> blockClip = type("world.level.ClipContext$Block");
        collider = blockClip.getField("COLLIDER").get(null);
        hits = type("world.entity.projectile.ProjectileUtil").getDeclaredMethod("getHitEntitiesAlong", entity, vec, vec, Predicate.class, vec, float.class, blockClip);
        hits.setAccessible(true);
        right = Class.forName("com.mojang.datafixers.util.Either").getMethod("right");
        hitEntity = type("world.phys.EntityHitResult").getMethod("getEntity");
        canHit = piercing.getMethod("canHitEntity", entity, entity);
        stab = nativePlayer.getMethod("stabAttack", slot, entity, float.class, boolean.class, boolean.class, boolean.class);
        attributeValue = living.getMethod("getAttributeValue", type("core.Holder"));
        attackDamage = type("world.entity.ai.attributes.Attributes").getField("ATTACK_DAMAGE").get(null);
        mainSlot = slot.getField("MAINHAND").get(null);
        mainHand = hand.getField("MAIN_HAND").get(null);
        onAttack = living.getMethod("onAttack");
        postPiercing = living.getMethod("postPiercingAttack");
        attackAnimation = stack.getMethod("getAttackAnimation");
        swing = living.getMethod("swingAndResetAttackStrength", hand, type("world.item.component.SwingAnimation"), boolean.class);
        makeSound = piercing.getMethod("makeSound", entity);
        makeHitSound = piercing.getMethod("makeHitSound", entity);
        recentContacts = living.getDeclaredField("recentKineticEnemies");
        recentContacts.setAccessible(true);
        ticker = living.getDeclaredField("attackStrengthTicker");
        ticker.setAccessible(true);
        dragonParent = type("world.entity.boss.enderdragon.EnderDragonPart").getField("parentMob");
        level = entity.getMethod("level");
        gameTime = type("world.level.Level").getMethod("getGameTime");
        broadcast = type("world.level.Level").getMethod("broadcastEntityEvent", entity, byte.class);
        remember = living.getMethod("rememberStabbedEntity", entity);
        stabbedCount = living.getMethod("stabbedEntities", Predicate.class);
        spearTrigger = type("advancements.triggers.CriteriaTriggers").getField("SPEAR_MOBS_TRIGGER").get(null);
        trigger = spearTrigger.getClass().getMethod("trigger", type("server.level.ServerPlayer"), int.class);
    }

    private static Class<?> type(String name) {
        try { return Class.forName("net.minecraft." + name); }
        catch (ClassNotFoundException error) { throw new IllegalStateException("missing Paper class: " + name, error); }
    }

    Object handle(Player player) throws ReflectiveOperationException { return handle.invoke(player); }

    boolean canAttack(Object player) throws ReflectiveOperationException {
        return !(boolean) immobile.invoke(player) && (boolean) clientLoaded.invoke(playerConnection.get(player));
    }

    Channel channel(Object player) throws ReflectiveOperationException {
        return (Channel) channelField.get(networkConnection.get(playerConnection.get(player)));
    }

    boolean isJabPacket(Object packet) throws ReflectiveOperationException {
        return actionPacket.isInstance(packet) && getAction.invoke(packet).toString().equals("STAB");
    }

    void vanillaJab(Object player, Object packet) throws ReflectiveOperationException {
        channelAction.invoke(playerConnection.get(player), packet);
    }

    Object chargingItem(Object player) throws ReflectiveOperationException {
        if (!(boolean) isUsing.invoke(player)) return null;
        Object item = useItem.invoke(player);
        return getComponent.invoke(item, kineticComponent) == null ? null : item;
    }

    boolean usingMainHand(Object player) throws ReflectiveOperationException { return usedHand.invoke(player) == mainHand; }
    int chargeTicks(Object player) throws ReflectiveOperationException { return (int) ticksUsing.invoke(player) - 1; }

    Object suppressVanillaCharge(Object player, Object original) {
        // Vanilla consults this map BEFORE checking speed/effects. Suppress its loop; our loop records only actual effects.
        return Proxy.newProxyInstance(recentContacts.getType().getClassLoader(), new Class<?>[]{recentContacts.getType()},
                (proxy, method, args) -> {
                    if (method.getName().equals("containsKey")) return true;
                    if (method.getName().equals("getLong")) return gameTime.invoke(level.invoke(player));
                    try { return method.invoke(original, args); }
                    catch (java.lang.reflect.InvocationTargetException error) { throw error.getCause(); }
                });
    }

    Collection<?> targets(Object player) throws ReflectiveOperationException {
        Predicate<Object> predicate = target -> {
            try { return (boolean) canHit.invoke(null, player, target); }
            catch (ReflectiveOperationException error) { throw new IllegalStateException(error); }
        };
        Object origin = eye.invoke(player);
        Object direction = look.invoke(player);
        Object from = add.invoke(origin, scale.invoke(direction, (double) BedrockSpearRules.MIN_REACH));
        double reach = (boolean) isCreative.invoke(player) ? BedrockSpearRules.CREATIVE_REACH : BedrockSpearRules.MAX_REACH;
        Object to = add.invoke(origin, scale.invoke(direction, reach));
        // Use the collider/occlusion implementation without Java's extra reach from forward movement.
        Object either = hits.invoke(null, player, origin, from, predicate, to, BedrockSpearRules.HITBOX_MARGIN, collider);
        return (Collection<?>) ((Optional<?>) right.invoke(either)).orElse(null);
    }

    Object target(Object hit) throws ReflectiveOperationException {
        Object target = hitEntity.invoke(hit);
        return dragonParent.getDeclaringClass().isInstance(target) ? dragonParent.get(target) : target;
    }

    org.bukkit.entity.Entity bukkit(Object target) throws ReflectiveOperationException {
        return (org.bukkit.entity.Entity) bukkitEntity.invoke(target);
    }

    double projectedSpeed(Object player, Object target) throws ReflectiveOperationException {
        return (double) dot.invoke(look.invoke(player), motion.invoke(null, target));
    }

    boolean charge(Object player, Object target, BedrockSpearRules.Charge effect) throws ReflectiveOperationException {
        return guard.attack(bukkit(player), bukkit(target), () -> (boolean) stab.invoke(player,
                handSlot.invoke(usedHand.invoke(player)), target, effect.damage(), effect.dealsDamage(), effect.knockback(), effect.dismount()));
    }

    void chargeFeedback(Object player, List<Object> targets) throws ReflectiveOperationException {
        if (targets.isEmpty()) return;
        for (Object target : targets) remember.invoke(player, target);
        broadcast.invoke(level.invoke(player), player, (byte) 2);
        trigger.invoke(spearTrigger, player, (int) stabbedCount.invoke(player, (Predicate<Object>) living::isInstance));
    }

    void jab(Object player) throws ReflectiveOperationException {
        Object item = mainItem.invoke(player);
        Object weapon = getComponent.invoke(item, piercingComponent);
        if (weapon == null) return;
        float damage = (float) ((double) attributeValue.invoke(player, attackDamage) + 1.0);
        boolean affected = false;
        int previousTicker = ticker.getInt(player);
        try {
            // Bedrock uses an item cooldown rather than Java's attack-strength warmup after switching items.
            ticker.setInt(player, 10000);
            Collection<?> targets = targets(player);
            if (targets != null) {
                for (Object hit : targets) {
                    Object target = target(hit);
                    affected |= guard.attack(bukkit(player), bukkit(target),
                            () -> (boolean) stab.invoke(player, mainSlot, target, damage, true, true, false));
                }
            }
        } finally {
            ticker.setInt(player, previousTicker);
        }
        onAttack.invoke(player);
        postPiercing.invoke(player); // Includes native Lunge, durability and exhaustion.
        if (affected) makeHitSound.invoke(weapon, player);
        makeSound.invoke(weapon, player);
        swing.invoke(player, mainHand, attackAnimation.invoke(item), false);
    }
}
