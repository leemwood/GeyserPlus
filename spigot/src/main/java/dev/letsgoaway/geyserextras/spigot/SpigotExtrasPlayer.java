package dev.letsgoaway.geyserextras.spigot;

import dev.letsgoaway.geyserextras.core.ExtrasPlayer;
import dev.letsgoaway.geyserextras.core.features.FreezingProgressBar;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.geysermc.geyser.api.connection.GeyserConnection;

import java.lang.reflect.Method;
import java.util.Set;

import static dev.letsgoaway.geyserextras.spigot.GeyserExtrasSpigot.SPIGOT;

public class SpigotExtrasPlayer extends ExtrasPlayer {
    public Player player;
    private Method freezeTicksAccessor;
    private Method maxFreezeTicksAccessor;
    private PotionEffectType freezingEffect;
    private volatile FreezingProgressBar freezingBar;

    public SpigotExtrasPlayer(GeyserConnection connection) {
        super(connection);
    }

    @Override
    public void startGame() {
        super.startGame();
        player = Bukkit.getPlayer(getJavaUUID());
        if (SPIGOT.getPlatformConfig().isShowFreezingProgressBar()) {
            try {
                freezeTicksAccessor = Player.class.getMethod("getFreezeTicks");
                maxFreezeTicksAccessor = Player.class.getMethod("getMaxFreezeTicks");
                // Older backends support powder snow without a Freezing status effect.
                freezingEffect = PotionEffectType.getByName("FREEZING");
                freezingBar = new FreezingProgressBar(session);
            } catch (NoSuchMethodException exception) {
                SPIGOT.getLogger().warning("Freeze progress bar is unavailable: missing " + exception.getMessage());
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (player == null) {
            if (getJavaUUID() == null) return;
            player = Bukkit.getPlayer(getJavaUUID());
            if (player == null) return;
        }
        if (freezingBar != null) updateFreezingProgress();
        if (SPIGOT.getBedrockRegions() != null) SPIGOT.getBedrockRegions().tick(session, player);
        if (SPIGOT.getPlatformConfig().isEnableBlockGhostingWorkaround() && ticks % 2 == 1) {
            float interactionRange = (float) session.getPlayerEntity().getBlockInteractionRange();
            player.getLineOfSight(Set.of(Material.AIR), Math.round(interactionRange)).forEach((targetBlock) -> {
                if (targetBlock != null) {
                    player.sendBlockChange(targetBlock.getLocation(), targetBlock.getBlockData());
                }
            });

        }
    }

    private void updateFreezingProgress() {
        try {
            int freezeTicks = (int) freezeTicksAccessor.invoke(player);
            int maxTicks = freezeTicks > 0 ? (int) maxFreezeTicksAccessor.invoke(player) : 0;
            PotionEffect effect = freezeTicks > 0 && freezingEffect != null ? player.getPotionEffect(freezingEffect) : null;
            freezingBar.update(freezeTicks, maxTicks, effect == null ? 0 : effect.getDuration());
        } catch (ReflectiveOperationException | RuntimeException exception) {
            freezingBar.close();
            freezingBar = null;
            SPIGOT.getLogger().warning("Freeze progress bar stopped after a backend API error: " + exception.getClass().getSimpleName());
        }
    }

    @Override
    public void onDisconnect() {
        if (freezingBar != null) freezingBar.close();
        super.onDisconnect();
    }

    @Override
    public void hungerSprintCancel() {
    }
}
