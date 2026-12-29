package dev.letsgoaway.geyserextras.spigot.config;

import lombok.Getter;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Comment;

@SuppressWarnings("FieldMayBeFinal")
@ConfigSerializable
@Getter

// TODO make wiki page/s to explain stuff better
public final class GeyserExtrasSpigotConfig {
    @Comment("""
            Forces block placements to not be hold-bridgable/scaffold-bridgeable.
            Requires 'disable-bedrock-scaffolding: true' in Geyser's config for forward block placements.
            """)
    private boolean enableJavaOnlyBlockPlacement = false;

    @Comment("Updates the blocks at the player's line of sight every tick to remove ghost blocks.")
    private boolean enableBlockGhostingWorkaround = false;

    @Comment("""
            EXPERIMENTAL: use Bedrock spear combat rules for all players on this backend.
            Requires Paper 26.3, 26.4 or 26.4.1 (or a compatible fork). Restart after changing this option.
            Applies Bedrock jab damage, a shared per-player jab cooldown, reach/hit tolerance,
            and velocity-based charge damage, knockback and dismount stages.
            Failed charge contacts do not consume the target's 10-tick cooldown.
            Damage, enchantments, armor and protection events still use the Java server pipeline.
            Client animations/UI, mob AI and Bedrock-specific enchantment formulas are not replaced.
            Install on the backend; a proxy or standalone Geyser extension cannot change Java combat.
            """)
    private boolean experimentalBedrockSpearBehavior = false;

    @Comment("""
            Show Bedrock players a freeze meter. A full bar means fully frozen.
            The title shows the remaining Freezing effect time when active.
            Requires getFreezeTicks() and getMaxFreezeTicks(). Restart after changing.
            """)
    private boolean showFreezingProgressBar = false;

    @Comment("""
            EXPERIMENTAL: project distant coordinates into fixed Bedrock regions on Paper 26.4.1.
            Requires Geyser's integrated resource pack. Restart after changing. Test worlds only.
            """)
    private boolean experimentalBedrockRegions = false;

    @Comment("Region half-width in blocks (multiple of 16, 16 to 65536). The central region is [-half, half).")
    private int bedrockRegionHalfWidth = 16384;

   /*
    @Comment("""
            Enables the Knockback Attack Sprint Workaround.
            In Java Edition, when you execute a Knockback Attack, the player stops sprinting for one tick.
            GeyserExtras works around this by tricking the Bedrock Edition client into having no hunger
            for one game tick, however this temporarily makes the hunger bar appear empty.
            """)
    private boolean enableKnockbackAttackSprintWorkaround = false;
    */

    /*
 @Comment("""
         Plays the Java Edition crop break and place sound for Bedrock Edition Players.
         """)
 private boolean enableCropSoundWorkaround = true;
*/
    @Comment("The version of the config. DO NOT CHANGE!")
    private int version = SpigotConfigLoader.LATEST_VERSION;
}
