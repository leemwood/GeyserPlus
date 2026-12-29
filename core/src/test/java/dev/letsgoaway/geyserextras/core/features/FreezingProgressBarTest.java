package dev.letsgoaway.geyserextras.core.features;

import net.kyori.adventure.text.TextComponent;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.packet.BossEventPacket;
import org.geysermc.geyser.entity.type.player.SessionPlayerEntity;
import org.geysermc.geyser.session.GeyserSession;
import org.geysermc.geyser.session.cache.EntityCache;
import org.geysermc.geyser.translator.text.MessageTranslator;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;

import static org.cloudburstmc.protocol.bedrock.packet.BossEventPacket.Action.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FreezingProgressBarTest {
    private final GeyserSession session = mock(GeyserSession.class);
    private final FreezingProgressBar bar = new FreezingProgressBar(session);
    private final Queue<Runnable> tasks = new ArrayDeque<>();

    FreezingProgressBarTest() {
        when(session.getEntityCache()).thenReturn(new EntityCache(session));
        when(session.locale()).thenReturn("en_us");
        doAnswer(call -> tasks.add(call.getArgument(0))).when(session).ensureInEventLoop(any());
    }

    @Test
    void noBarForThawedPlayersOrInvalidThresholds() {
        bar.update(0, 140, 900);
        bar.update(-10, 140, 0);
        bar.update(40, 0, 0);
        bar.update(40, -1, 0);
        assertTrue(tasks.isEmpty());
    }

    @Test
    void powderSnowShowsFreezeLevelWithoutEffectTimer() {
        bar.update(30, 120, 0);
        bar.update(30, 120, 0);
        bar.update(30, 60, 0);
        bar.update(90, 60, 0);
        bar.update(120, 60, 0);
        bar.update(0, 60, 0);
        bar.update(0, 60, 0);
        assertEquals(4, tasks.size());
        verify(session, never()).getEntityCache();
        flush();
        var events = bossEvents(5);
        assertEquals(List.of(CREATE, UPDATE_PERCENTAGE, UPDATE_NAME, UPDATE_PERCENTAGE, REMOVE),
                events.stream().map(BossEventPacket::getAction).toList());
        assertEquals("Freezing", events.getFirst().getTitle());
        assertEquals(0.25f, events.getFirst().getHealthPercentage());
        assertEquals(0.5f, events.get(1).getHealthPercentage());
        assertEquals("Fully frozen", events.get(2).getTitle());
        assertEquals(1f, events.get(3).getHealthPercentage());
        assertEquals(1, events.stream().map(BossEventPacket::getBossUniqueEntityId).distinct().count());
    }

    @Test
    void fullBarCountsDownIndependentlyAndStaysUntilCompletelyThawed() {
        when(session.locale()).thenReturn("zh_CN");
        bar.update(140, 140, 247);
        bar.update(140, 140, 241);
        bar.update(140, 140, 240);
        bar.update(140, 140, 1);
        bar.update(138, 140, 0);
        bar.update(2, 140, 0);
        bar.update(0, 140, 0);
        bar.update(0, 140, 0);
        flush();
        var events = bossEvents(7);
        assertEquals(List.of(CREATE, UPDATE_NAME, UPDATE_NAME, UPDATE_NAME, UPDATE_PERCENTAGE, UPDATE_PERCENTAGE, REMOVE),
                events.stream().map(BossEventPacket::getAction).toList());
        assertEquals(1f, events.getFirst().getHealthPercentage());
        assertEquals("已完全冻结 | 效果剩余 0:13", events.getFirst().getTitle());
        assertEquals("已完全冻结 | 效果剩余 0:12", events.get(1).getTitle());
        assertEquals("已完全冻结 | 效果剩余 0:01", events.get(2).getTitle());
        assertEquals("解冻中", events.get(3).getTitle());
        assertEquals(138f / 140, events.get(4).getHealthPercentage());
        assertEquals(2f / 140, events.get(5).getHealthPercentage());
    }

    @Test
    void effectExpiringInPowderSnowDoesNotImplyThawing() {
        bar.update(140, 140, -1);
        bar.update(140, 140, 0);
        flush();
        var events = bossEvents(2);
        assertEquals("Fully frozen | Effect: \u221e", events.getFirst().getTitle());
        assertEquals(UPDATE_NAME, events.getLast().getAction());
        assertEquals("Fully frozen", events.getLast().getTitle());
    }

    @Test
    void refreezingRestartsTimerDuringAndAfterThaw() {
        bar.update(70, 140, 0);
        bar.update(68, 140, 0);
        bar.update(69, 140, 1800);
        bar.update(0, 140, 0);
        bar.update(1, 140, 900);
        flush();
        var events = bossEvents(7);
        assertEquals("Thawing", events.get(1).getTitle());
        assertEquals("Freezing | Effect: 1:30", events.get(3).getTitle());
        assertEquals(REMOVE, events.get(5).getAction());
        assertEquals(CREATE, events.getLast().getAction());
        assertEquals("Freezing | Effect: 0:45", events.getLast().getTitle());
    }

    @Test
    void disconnectRemovesVisibleBarAndDiscardsPendingUpdates() {
        bar.update(70, 140, 900);
        flush();
        bar.update(80, 140, 880);
        bar.close();
        bar.close();
        bar.update(140, 140, 800);
        flush();
        var events = bossEvents(2);
        assertEquals(CREATE, events.getFirst().getAction());
        assertEquals(REMOVE, events.getLast().getAction());
        assertEquals(events.getFirst().getBossUniqueEntityId(), events.getLast().getBossUniqueEntityId());
    }

    @Test
    void queuedCreationIsIgnoredAfterSessionCloses() {
        bar.update(50, 140, 0);
        when(session.isClosed()).thenReturn(true);
        tasks.remove().run();
        verify(session, never()).getEntityCache();
    }

    private void flush() {
        SessionPlayerEntity player = mock(SessionPlayerEntity.class);
        when(session.getPlayerEntity()).thenReturn(player);
        when(player.position()).thenReturn(Vector3f.ZERO);
        try (var translator = mockStatic(MessageTranslator.class)) {
            translator.when(() -> MessageTranslator.convertMessage(any(TextComponent.class), anyString()))
                    .thenAnswer(call -> call.getArgument(0, TextComponent.class).content());
            while (!tasks.isEmpty()) tasks.remove().run();
        }
    }

    private List<BossEventPacket> bossEvents(int count) {
        var packets = ArgumentCaptor.forClass(BossEventPacket.class);
        verify(session, times(count)).sendUpstreamPacket(packets.capture());
        return packets.getAllValues();
    }
}
