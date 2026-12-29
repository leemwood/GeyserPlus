package dev.letsgoaway.geyserextras.spigot.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Rules from Mojang/bedrock-samples behavior_pack/items/*_spear.json. Speeds are blocks/second. */
public final class BedrockSpearRules {
    public static final float MIN_REACH = 2.0f;
    public static final float MAX_REACH = 4.5f;
    public static final float CREATIVE_REACH = 7.5f;
    public static final float HITBOX_MARGIN = 0.25f;
    public static final int CONTACT_COOLDOWN = 10;

    public enum Tier {
        WOODEN(13, 15, 0.7, 300, 200, 100, 14),
        STONE(15, 14, 0.82, 275, 180, 90, 13),
        COPPER(17, 13, 0.82, 250, 165, 80, 12),
        IRON(19, 12, 0.95, 225, 135, 50, 11),
        GOLDEN(19, 14, 0.7, 275, 170, 70, 13),
        DIAMOND(21, 10, 1.075, 200, 130, 60, 10),
        NETHERITE(23, 8, 1.2, 175, 110, 50, 9);

        public final int jabCooldown, delay, damageDuration, knockbackDuration, dismountDuration;
        public final double damageMultiplier, dismountSpeed;

        Tier(int jabCooldown, int delay, double multiplier, int damageDuration,
             int knockbackDuration, int dismountDuration, double dismountSpeed) {
            this.jabCooldown = jabCooldown;
            this.delay = delay;
            this.damageMultiplier = multiplier;
            this.damageDuration = damageDuration;
            this.knockbackDuration = knockbackDuration;
            this.dismountDuration = dismountDuration;
            this.dismountSpeed = dismountSpeed;
        }

        public static Tier of(String material) {
            if (!material.endsWith("_SPEAR")) return null;
            try {
                return valueOf(material.substring(0, material.length() - 6));
            } catch (IllegalArgumentException ignored) {
                return null;
            }
        }
    }

    public record Charge(float damage, boolean dealsDamage, boolean knockback, boolean dismount) {
        public boolean hasEffect() { return dealsDamage || knockback || dismount; }
    }

    public static Charge charge(Tier tier, int usedTicks, double attackerSpeed, double targetSpeed) {
        int elapsed = usedTicks - tier.delay;
        if (elapsed < 0 || !Double.isFinite(attackerSpeed) || !Double.isFinite(targetSpeed)) {
            return new Charge(0, false, false, false);
        }
        double relativeSpeed = Math.max(0, attackerSpeed - targetSpeed);
        boolean damage = elapsed <= tier.damageDuration && relativeSpeed >= 4.6;
        boolean knockback = elapsed <= tier.knockbackDuration && attackerSpeed >= 5.1;
        boolean dismount = elapsed <= tier.dismountDuration && attackerSpeed >= tier.dismountSpeed;
        // Bedrock's kinetic damage_modifier defaults to zero; do not add Java's base player damage.
        return new Charge((float) Math.floor(relativeSpeed * tier.damageMultiplier), damage, knockback, dismount);
    }

    /** A missed/cancelled contact never advances this clock. Shared across charge restarts and spear swaps. */
    public static final class Cooldowns {
        private long nextJab = Long.MIN_VALUE;
        private final Map<UUID, Long> contacts = new HashMap<>();

        public boolean tryJab(long tick, Tier tier) {
            if (tick < nextJab) return false;
            nextJab = tick + tier.jabCooldown;
            return true;
        }

        public boolean canContact(UUID target, long tick) {
            return tick - contacts.getOrDefault(target, tick - CONTACT_COOLDOWN) >= CONTACT_COOLDOWN;
        }

        public void recordContact(UUID target, long tick) { contacts.put(target, tick); }

        public void prune(long tick) {
            contacts.values().removeIf(previous -> tick - previous >= CONTACT_COOLDOWN);
        }
    }

    private BedrockSpearRules() { }
}
