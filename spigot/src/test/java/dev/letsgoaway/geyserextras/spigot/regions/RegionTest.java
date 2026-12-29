package dev.letsgoaway.geyserextras.spigot.regions;

import org.cloudburstmc.math.vector.Vector3d;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.geysermc.mcprotocollib.protocol.data.game.entity.object.Direction;
import org.geysermc.mcprotocollib.protocol.data.game.entity.player.Hand;
import org.geysermc.mcprotocollib.protocol.data.game.entity.player.PlayerAction;
import org.geysermc.mcprotocollib.protocol.data.game.entity.player.PositionElement;
import org.geysermc.mcprotocollib.protocol.data.game.level.block.BlockChangeEntry;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.entity.player.ClientboundPlayerPositionPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.level.ClientboundSectionBlocksUpdatePacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.serverbound.level.ServerboundAcceptTeleportationPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.serverbound.player.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RegionTest {
    @Test
    void halfOpenEdgesAndDiagonalWrap() {
        assertEquals("1-1", Region.HOME.name(16));
        assertSame(Region.HOME, Region.at(Math.nextDown(16d), -16, 16));
        assertEquals(new Region(-32, 0), Region.at(Math.nextDown(-16d), 0, 16));
        assertEquals(new Region(-32, 32), Region.at(-48, 16, 16));
        var corner = Vector3d.from(16.25, 64.5, -16.125);
        var next = Region.at(corner.getX(), corner.getZ(), 16);
        assertEquals("2-2", next.name(16));
        assertEquals(Vector3d.from(-15.75, 64.5, 15.875), next.local(corner));
        assertEquals(corner.toInt(), next.real(next.local(corner.toInt())));
    }

    @Test
    void validatesChunkAlignment() {
        for (int half : new int[]{0, -16, 8, 17, 65552}) {
            assertThrows(IllegalArgumentException.class, () -> Region.at(0, 0, half));
        }
        assertEquals(new Region(96, -96), Region.at(48, -49, 48));
    }

    @Test
    void subtractsBeforeFloatConversionAndRestoresOnlyForThisViewer() {
        var real = Vector3d.from(20_000_000.375, 87.25, -20_000_000.625);
        var offset = Region.at(real.getX(), real.getZ(), 16384);
        var local = offset.local(real).toFloat();
        assertTrue(Math.abs(local.getX()) < 16384 && Math.abs(local.getZ()) < 16384);
        var move = new ServerboundMovePlayerPosRotPacket(true, false, local.getX(), local.getY(), local.getZ(), 15, 25);
        var outbound = new RegionOutbound();
        outbound.switchTo(offset);
        var translated = (ServerboundMovePlayerPosRotPacket) outbound.translate(move);
        assertEquals(real, Vector3d.from(translated.getX(), translated.getY(), translated.getZ()));
        assertSame(move, new RegionOutbound().translate(move));
    }

    @Test
    void mixedRelativeTeleportResolvesAgainstOldOffsetInDoublePrecision() {
        var previous = new Region(20_000_000, -20_000_000);
        var packet = new ClientboundPlayerPositionPacket(4, Vector3d.from(.5, 1, -123.25), Vector3d.ZERO,
                0, 0, List.of(PositionElement.X, PositionElement.Y));
        var pos = RegionSession.destination(packet, Vector3f.from(15.875, 60, 12), previous);
        assertEquals(Vector3d.from(20_000_016.375, 61, -123.25), pos);
        assertEquals(-15.625, Region.at(pos.getX(), pos.getZ(), 16).local(pos).getX());
    }

    @Test
    void confirmationsUseTheirOwnRegionEvenOutOfOrder() {
        var outbound = new RegionOutbound();
        outbound.remember(1, Region.HOME);
        outbound.switchTo(new Region(32, -32));
        outbound.remember(2, new Region(32, -32));
        outbound.switchTo(new Region(64, 0));
        var old = new ServerboundAcceptTeleportationPacket(1, 2.5, 70, 3.5, 0, 0);
        var newer = old.withId(2);
        assertEquals(newer.withX(34.5).withZ(-28.5), outbound.translate(newer));
        assertEquals(old, outbound.translate(old));
        assertNull(outbound.translate(newer));
    }

    @Test
    void projectsTheWholeSectionRelativeToTheViewerAcrossAnEdge() {
        var a = new BlockChangeEntry(Vector3i.from(15, 65, -17), 10);
        var b = new BlockChangeEntry(Vector3i.from(10, 67, -21), 22);
        var packet = new ClientboundSectionBlocksUpdatePacket(0, 4, -2, a, b);
        var local = RegionTranslations.section(new Region(32, -32), packet);
        assertEquals(-2, local.getChunkX());
        assertEquals(4, local.getChunkY());
        assertEquals(0, local.getChunkZ());
        assertEquals(Vector3i.from(-17, 65, 15), local.getEntries()[0].getPosition());
        assertEquals(Vector3i.from(-22, 67, 11), local.getEntries()[1].getPosition());
        assertEquals(22, local.getEntries()[1].getBlock());
        assertSame(a, packet.getEntries()[0]);
    }

    @Test
    void useAndBreakMapToRealBlockButDropsRetainSentinel() {
        var outbound = new RegionOutbound();
        var offset = new Region(32, -32);
        outbound.switchTo(offset);
        var pos = Vector3i.from(-17, 65, 15);
        var use = new ServerboundUseItemOnPacket(pos, Direction.UP, Hand.MAIN_HAND, .25f, .5f, .125f, false, false, 23);
        var dig = new ServerboundPlayerActionPacket(PlayerAction.START_DESTROY_BLOCK, pos, Direction.NORTH, 24);
        var drop = new ServerboundPlayerActionPacket(PlayerAction.DROP_ITEM, Vector3i.ZERO, Direction.DOWN, 0);
        assertNull(outbound.translate(use));
        assertNull(outbound.translate(dig));
        assertSame(drop, outbound.translate(drop));
        outbound.confirmed();
        assertEquals(use.withPosition(offset.real(pos)), outbound.translate(use));
        assertEquals(dig.withPosition(offset.real(pos)), outbound.translate(dig));
        assertSame(drop, outbound.translate(drop));
        outbound.switchTo(Region.HOME);
        assertNull(outbound.translate(dig));
        outbound.confirmed();
        assertSame(dig, outbound.translate(dig));
    }
}
