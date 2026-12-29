package dev.letsgoaway.geyserextras.spigot.regions;

import org.cloudburstmc.math.vector.Vector3d;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.packet.ChangeDimensionPacket;
import org.cloudburstmc.protocol.bedrock.packet.MovePlayerPacket;
import org.geysermc.geyser.entity.type.player.SessionPlayerEntity;
import org.geysermc.geyser.level.BedrockDimension;
import org.geysermc.geyser.session.GeyserSession;
import org.geysermc.geyser.session.cache.TeleportCache;
import org.geysermc.geyser.util.ChunkUtils;
import org.geysermc.mcprotocollib.protocol.data.game.entity.player.PositionElement;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.entity.player.ClientboundPlayerPositionPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.serverbound.level.ServerboundAcceptTeleportationPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.serverbound.player.ServerboundMovePlayerPosPacket;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RegionSessionTest {
    private final GeyserSession session = mock(GeyserSession.class, RETURNS_DEEP_STUBS);
    private final SessionPlayerEntity player = mock(SessionPlayerEntity.class);
    private final Queue<Runnable> writes = new ArrayDeque<>();
    private final RegionSession state = new RegionSession(session, 16);

    @BeforeEach
    void init() {
        when(session.isSpawned()).thenReturn(true);
        when(session.isLoggedIn()).thenReturn(true);
        when(session.getPlayerEntity()).thenReturn(player);
        when(session.getBedrockDimension()).thenReturn(BedrockDimension.OVERWORLD);
        when(session.getBedrockOverworldDimension()).thenReturn(BedrockDimension.OVERWORLD);
        when(session.getUnconfirmedTeleport()).thenReturn(null);
        when(session.getCollisionManager().adjustPositionForBedrock(any())).thenAnswer(i -> i.getArgument(0));
        var loop = session.getDownstream().getSession().getChannel().eventLoop();
        doAnswer(i -> writes.add(i.getArgument(0))).when(loop).execute(any());
        when(player.getMotion()).thenReturn(Vector3f.from(.25, 0, -.5));
        when(player.getLastTickEndVelocity()).thenReturn(Vector3f.ZERO);
        when(player.position()).thenReturn(Vector3f.from(16.125, 70, -16.25));
    }

    @Test
    void walkAcrossCornerOnceAndWaitForCorrectClientPosition() {
        try (var chunks = mockStatic(ChunkUtils.class)) {
            state.tick(16, 70, -17);
            var local = Vector3f.from(-15.875, 70, 15.75);
            assertEquals("2-2", state.region.name(16));
            assertTrue(state.takeRefresh());
            assertFalse(state.takeRefresh());
            var dimensions = ArgumentCaptor.forClass(ChangeDimensionPacket.class);
            verify(session, times(2)).sendUpstreamPacket(dimensions.capture());
            assertEquals(List.of(1, 0), dimensions.getAllValues().stream().map(ChangeDimensionPacket::getDimension).toList());
            verify(session).sendUpstreamPacket(isA(MovePlayerPacket.class));
            verify(player).setPosition(local);
            verify(player).setMotion(Vector3f.from(.25, 0, -.5));
            chunks.verify(() -> ChunkUtils.updateChunkPosition(session, local.toInt()));
            var pending = ArgumentCaptor.forClass(TeleportCache.class);
            verify(session).setUnconfirmedTeleport(pending.capture());
            assertFalse(pending.getValue().canConfirm(player.position()));
            assertTrue(pending.getValue().canConfirm(local));
            when(session.getUnconfirmedTeleport()).thenReturn(pending.getValue());
            when(player.position()).thenReturn(local);
            state.tick(15, 70, -16);
            assertFalse(state.takeRefresh());
            var move = new ServerboundMovePlayerPosPacket(true, false, -15.875, 70, 15.75);
            assertSame(move, state.outbound.translate(move));
            writes.remove().run();
            assertEquals(move.withX(16.125).withZ(-16.25), state.outbound.translate(move));
            verify(session, never()).sendDownstreamGamePacket(any());
        }
    }

    @Test
    void distantLoginRemapsBeforeSpawnWithoutExtraDimensionHop() {
        when(session.isSpawned()).thenReturn(false);
        var real = Vector3d.from(20_000_000.375, 72, -20_000_000.625);
        var packet = new ClientboundPlayerPositionPacket(11, real, Vector3d.ZERO, 90, 0, List.of());
        var result = state.teleport(packet);
        assertEquals(Vector3d.from(.375, 72, -.625), result.getPosition());
        verify(session, never()).sendUpstreamPacket(isA(ChangeDimensionPacket.class));
        writes.forEach(Runnable::run);
        var ack = new ServerboundAcceptTeleportationPacket(11, .375, 72, -.625, 90, 0);
        assertEquals(ack.withX(real.getX()).withZ(real.getZ()), state.outbound.translate(ack));
    }

    @Test
    void relativeCrossingResolvesBeforeDimensionChangeAndPreservesRotation() {
        when(player.getYaw()).thenReturn(15f);
        try (var ignored = mockStatic(ChunkUtils.class)) {
            var packet = new ClientboundPlayerPositionPacket(12, Vector3d.from(.25, 0, -8), Vector3d.ZERO, 10, 0,
                    List.of(PositionElement.X, PositionElement.Y, PositionElement.Y_ROT));
            var result = state.teleport(packet);
            assertEquals(Vector3d.from(-15.625, 70, -8), result.getPosition());
            assertEquals(25f, result.getYRot());
            assertTrue(result.getRelatives().isEmpty());
            assertEquals(new Region(32, 0), state.region);
            assertTrue(state.takeRefresh());
        }
    }
}
