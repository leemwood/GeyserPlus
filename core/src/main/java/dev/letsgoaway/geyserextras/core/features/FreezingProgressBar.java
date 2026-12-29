package dev.letsgoaway.geyserextras.core.features;

import net.kyori.adventure.text.Component;
import org.geysermc.geyser.session.GeyserSession;
import org.geysermc.geyser.session.cache.BossBar;

import java.util.Locale;
import java.util.UUID;

public final class FreezingProgressBar implements AutoCloseable {
    private enum Phase { FREEZING, FROZEN, THAWING }

    private final GeyserSession session;
    private final UUID id = UUID.randomUUID();
    private float lastProgress;
    private Phase lastPhase = Phase.FREEZING;
    private int lastEffectSeconds;
    private volatile boolean closed;

    public FreezingProgressBar(GeyserSession session) {
        this.session = session;
    }

    // Sample on the server thread, but only touch the entity cache on the session event loop.
    public void update(int ticks, int maxTicks, int effectTicks) {
        float progress = ticks <= 0 || maxTicks <= 0 ? 0 : Math.min(1f, (float) ticks / maxTicks);
        if (closed || (progress == 0 && lastProgress == 0)) return;
        // A full bar can stay full for the entire effect. Its timer is independent of the frozen fraction.
        int seconds = effectTicks < 0 ? -1 : Math.ceilDiv(effectTicks, 20);
        boolean progressChanged = progress != lastProgress;
        Phase phase = phaseFor(progress);
        boolean titleChanged = phase != lastPhase || seconds != lastEffectSeconds;
        if (!progressChanged && !titleChanged) return;
        lastProgress = progress;
        lastPhase = phase;
        lastEffectSeconds = seconds;
        session.ensureInEventLoop(() -> {
            if (closed || session.isClosed()) return;
            var cache = session.getEntityCache();
            if (progress == 0) {
                cache.removeBossBar(id);
                return;
            }
            BossBar bar = cache.getBossBar(id);
            if (bar == null) {
                cache.addBossBar(id, new BossBar(session, cache.nextEntityId(),
                        title(phase, seconds), progress, 1, 0, 0));
            } else {
                if (titleChanged) bar.updateTitle(title(phase, seconds));
                if (progressChanged) bar.updateHealth(progress);
            }
        });
    }

    private Phase phaseFor(float progress) {
        if (progress == lastProgress) return lastPhase;
        if (progress == 1) return Phase.FROZEN;
        return progress < lastProgress ? Phase.THAWING : Phase.FREEZING;
    }

    private Component title(Phase phase, int seconds) {
        String locale = session.locale().toLowerCase(Locale.ROOT);
        boolean zh = locale.startsWith("zh");
        String time = seconds < 0 ? "\u221e" : String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
        if (!zh && !locale.startsWith("en")) {
            Component name = Component.translatable("effect.minecraft.freezing", "Freezing");
            return seconds == 0 ? name : name.append(Component.text(" | " + time));
        }
        String state = switch (phase) {
            case FREEZING -> zh ? "冰冻中" : "Freezing";
            case FROZEN -> zh ? "已完全冻结" : "Fully frozen";
            case THAWING -> zh ? "解冻中" : "Thawing";
        };
        return Component.text(seconds == 0 ? state : state + (zh ? " | 效果剩余 " : " | Effect: ") + time);
    }

    @Override
    public void close() {
        if (closed) return;
        closed = true;
        session.ensureInEventLoop(() -> session.getEntityCache().removeBossBar(id));
    }
}
