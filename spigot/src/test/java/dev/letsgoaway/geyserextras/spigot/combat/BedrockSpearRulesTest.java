package dev.letsgoaway.geyserextras.spigot.combat;

import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static dev.letsgoaway.geyserextras.spigot.combat.BedrockSpearRules.*;

class BedrockSpearRulesTest {
    @Test
    void serverOwnerMustExplicitlyEnableTheExperiment() {
        assertFalse(new dev.letsgoaway.geyserextras.spigot.config.GeyserExtrasSpigotConfig()
                .isExperimentalBedrockSpearBehavior());
    }

    @Test
    void stationaryContactDoesNotPreventTheNextTickFromHitting() {
        var cooldowns = new Cooldowns();
        UUID target = UUID.randomUUID();
        var missed = charge(Tier.NETHERITE, 20, 0, 0);
        assertFalse(missed.hasEffect());
        assertTrue(cooldowns.canContact(target, 100));
        var moving = charge(Tier.NETHERITE, 21, 5, 0);
        assertTrue(moving.dealsDamage());
        assertEquals(6, moving.damage());
        assertTrue(cooldowns.canContact(target, 101));
    }

    @Test
    void actualHitsHaveAnIndependentTenTickCooldownPerTarget() {
        var cooldowns = new Cooldowns();
        UUID first = UUID.randomUUID(), second = UUID.randomUUID();
        cooldowns.recordContact(first, 100);
        assertFalse(cooldowns.canContact(first, 109));
        assertTrue(cooldowns.canContact(first, 110));
        assertTrue(cooldowns.canContact(second, 101));
        cooldowns.prune(110);
        assertTrue(cooldowns.canContact(first, 110));
    }

    @Test
    void jabCooldownIsSharedAcrossSpearTiersAndDoesNotBlockCharge() {
        var cooldowns = new Cooldowns();
        assertTrue(cooldowns.tryJab(100, Tier.NETHERITE));
        assertFalse(cooldowns.tryJab(101, Tier.WOODEN));
        assertFalse(cooldowns.tryJab(122, Tier.DIAMOND));
        assertTrue(charge(Tier.NETHERITE, 8, 6, 0).dealsDamage());
        assertTrue(cooldowns.tryJab(123, Tier.WOODEN));
        assertFalse(cooldowns.tryJab(135, Tier.IRON));
        assertTrue(cooldowns.tryJab(136, Tier.IRON));
    }

    @Test
    void stationaryDefenderCanDamageAnApproachingTargetButCannotKnockItBack() {
        var effect = charge(Tier.WOODEN, 15, 0, -6);
        assertTrue(effect.dealsDamage());
        assertEquals(4, effect.damage());
        assertFalse(effect.knockback());
        assertFalse(effect.dismount());
        assertFalse(charge(Tier.WOODEN, 15, 0, 6).hasEffect());
    }

    @Test
    void delayAndStageBoundariesMatchBedrock() {
        for (Tier tier : Tier.values()) {
            assertFalse(charge(tier, tier.delay - 1, 20, 0).hasEffect());
            assertTrue(charge(tier, tier.delay, 20, 0).dismount());
            assertTrue(charge(tier, tier.delay + tier.dismountDuration, 20, 0).dismount());
            assertFalse(charge(tier, tier.delay + tier.dismountDuration + 1, 20, 0).dismount());
            assertTrue(charge(tier, tier.delay + tier.knockbackDuration, 20, 0).knockback());
            assertFalse(charge(tier, tier.delay + tier.knockbackDuration + 1, 20, 0).knockback());
            assertTrue(charge(tier, tier.delay + tier.damageDuration, 20, 0).dealsDamage());
            assertFalse(charge(tier, tier.delay + tier.damageDuration + 1, 20, 0).hasEffect());
        }
    }

    @Test
    void damageIsFlooredAfterApplyingTheMultiplierWithoutJavaBaseDamage() {
        assertEquals(6, charge(Tier.NETHERITE, 8, 5.6, 0).damage());
        assertEquals(13, charge(Tier.NETHERITE, 8, 5.6, -5.6).damage());
        assertEquals(0, charge(Tier.NETHERITE, 8, 5.6, 8).damage());
        assertFalse(charge(Tier.NETHERITE, 8, Double.NaN, 0).hasEffect());
        assertFalse(charge(Tier.NETHERITE, 8, 0, Double.POSITIVE_INFINITY).hasEffect());
    }

    @Test
    void speedThresholdsAreIndependent() {
        assertFalse(charge(Tier.NETHERITE, 8, 4.59, 0).hasEffect());
        assertTrue(charge(Tier.NETHERITE, 8, 4.6, 0).dealsDamage());
        assertFalse(charge(Tier.NETHERITE, 8, 5.09, 0).knockback());
        assertTrue(charge(Tier.NETHERITE, 8, 5.1, 0).knockback());
        assertTrue(charge(Tier.NETHERITE, 8, 9, 9).dismount());
        assertFalse(charge(Tier.NETHERITE, 8, 9, 9).dealsDamage());
    }

    @Test
    void onlyVanillaSpearMaterialsAreManaged() {
        assertEquals(Tier.NETHERITE, Tier.of("NETHERITE_SPEAR"));
        assertEquals(Tier.GOLDEN, Tier.of("GOLDEN_SPEAR"));
        assertNull(Tier.of("TRIDENT"));
        assertNull(Tier.of("NETHERITE_SWORD"));
        assertNull(Tier.of("CUSTOM_SPEAR"));
    }
}
