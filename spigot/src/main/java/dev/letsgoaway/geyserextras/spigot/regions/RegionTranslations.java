package dev.letsgoaway.geyserextras.spigot.regions;

import org.geysermc.geyser.registry.Registries;
import org.geysermc.geyser.session.GeyserSession;
import org.geysermc.geyser.translator.protocol.PacketTranslator;
import org.geysermc.mcprotocollib.network.packet.Packet;
import org.geysermc.mcprotocollib.protocol.data.game.entity.MinecartStep;
import org.geysermc.mcprotocollib.protocol.data.game.entity.metadata.GlobalPos;
import org.geysermc.mcprotocollib.protocol.data.game.entity.player.PositionElement;
import org.geysermc.mcprotocollib.protocol.data.game.level.block.BlockChangeEntry;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.ClientboundRespawnPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.entity.*;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.entity.player.ClientboundPlayerLookAtPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.entity.player.ClientboundPlayerPositionPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.level.*;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.level.border.ClientboundInitializeBorderPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.level.border.ClientboundSetBorderCenterPacket;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

/** Translate before Geyser constructs float positions. Keep existing translator overrides in the chain. */
final class RegionTranslations {
    private final Map<GeyserSession, RegionSession> sessions;
    private final List<Runnable> restore = new ArrayList<>();

    RegionTranslations(Map<GeyserSession, RegionSession> sessions) {
        this.sessions = sessions;
    }

    void install() {
        bind(ClientboundPlayerPositionPacket.class, RegionSession::teleport);
        bind(ClientboundRespawnPacket.class, RegionSession::respawn);
        bind(ClientboundInitializeBorderPacket.class, (s, p) -> {
            s.border(p.getNewCenterX(), p.getNewCenterZ());
            return p.withNewCenterX(p.getNewCenterX() - s.region.x()).withNewCenterZ(p.getNewCenterZ() - s.region.z());
        });
        bind(ClientboundSetBorderCenterPacket.class, (s, p) -> {
            s.border(p.getNewCenterX(), p.getNewCenterZ());
            return p.withNewCenterX(p.getNewCenterX() - s.region.x()).withNewCenterZ(p.getNewCenterZ() - s.region.z());
        });
        project(ClientboundLevelChunkWithLightPacket.class, (r, p) -> p.withX(p.getX() - (r.x() >> 4)).withZ(p.getZ() - (r.z() >> 4)));
        project(ClientboundForgetLevelChunkPacket.class, (r, p) -> p.withX(p.getX() - (r.x() >> 4)).withZ(p.getZ() - (r.z() >> 4)));
        project(ClientboundSetChunkCacheCenterPacket.class, (r, p) -> p.withChunkX(p.getChunkX() - (r.x() >> 4)).withChunkZ(p.getChunkZ() - (r.z() >> 4)));
        project(ClientboundSectionBlocksUpdatePacket.class, RegionTranslations::section);
        project(ClientboundBlockUpdatePacket.class, (r, p) -> p.withEntry(block(r, p.getEntry())));
        project(ClientboundBlockEntityDataPacket.class, (r, p) -> p.withPosition(r.local(p.getPosition())));
        project(ClientboundBlockEventPacket.class, (r, p) -> p.withPosition(r.local(p.getPosition())));
        project(ClientboundBlockDestructionPacket.class, (r, p) -> p.withPosition(r.local(p.getPosition())));
        project(ClientboundOpenSignEditorPacket.class, (r, p) -> p.withPosition(r.local(p.getPosition())));
        project(ClientboundLevelEventPacket.class, (r, p) -> p.withPosition(r.local(p.getPosition())));
        project(ClientboundLevelParticlesPacket.class, (r, p) -> p.withX(p.getX() - r.x()).withZ(p.getZ() - r.z()));
        project(ClientboundSoundPacket.class, (r, p) -> p.withX(p.getX() - r.x()).withZ(p.getZ() - r.z()));
        project(ClientboundExplodePacket.class, (r, p) -> p.withCenter(r.local(p.getCenter())));
        project(ClientboundSetDefaultSpawnPositionPacket.class, (r, p) -> p.withGlobalPos(
                new GlobalPos(p.getGlobalPos().getDimension(), r.local(p.getGlobalPos().getPosition()))));
        project(ClientboundPlayerLookAtPacket.class, (r, p) -> p.withX(p.getX() - r.x()).withZ(p.getZ() - r.z()));
        project(ClientboundAddEntityPacket.class, (r, p) -> p.withX(p.getX() - r.x()).withZ(p.getZ() - r.z()));
        project(ClientboundMoveVehiclePacket.class, (r, p) -> p.withPosition(r.local(p.getPosition())));
        project(ClientboundTeleportEntityPacket.class, (r, p) -> p.withPosition(p.getPosition().sub(
                p.getRelatives().contains(PositionElement.X) ? 0 : r.x(), 0,
                p.getRelatives().contains(PositionElement.Z) ? 0 : r.z())));
        project(ClientboundMoveMinecartPacket.class, (r, p) -> p.withLerpSteps(p.getLerpSteps().stream()
                .map(step -> new MinecartStep(r.local(step.position()), step.movement(), step.yRot(), step.xRot(), step.weight())).toList()));
        project(ClientboundEntityPositionSyncPacket.class, (r, p) -> p.getEndPosition() != null
                ? p.withEndPosition(r.local(p.getEndPosition()))
                : p.withSteps(p.getSteps().stream().map(step -> new ClientboundEntityPositionSyncPacket.PositionStep(
                        r.local(step.position()), step.tickOffset())).toList()));
    }

    static ClientboundSectionBlocksUpdatePacket section(Region r, ClientboundSectionBlocksUpdatePacket p) {
        BlockChangeEntry[] entries = new BlockChangeEntry[p.getEntries().length];
        for (int i = 0; i < entries.length; i++) entries[i] = block(r, p.getEntries()[i]);
        return new ClientboundSectionBlocksUpdatePacket(p.getChunkX() - (r.x() >> 4), p.getChunkY(),
                p.getChunkZ() - (r.z() >> 4), entries);
    }

    private static BlockChangeEntry block(Region r, BlockChangeEntry entry) {
        return new BlockChangeEntry(r.local(entry.getPosition()), entry.getBlock());
    }

    private <P extends Packet> void project(Class<P> type, BiFunction<Region, P, P> mapper) {
        bind(type, (s, p) -> s.region.equals(Region.HOME) ? p : mapper.apply(s.region, p));
    }

    @SuppressWarnings("unchecked")
    private <P extends Packet> void bind(Class<P> type, BiFunction<RegionSession, P, P> mapper) {
        var registry = Registries.JAVA_PACKET_TRANSLATORS;
        var original = (PacketTranslator<P>) registry.get(type);
        if (original == null) throw new IllegalStateException("Missing translator: " + type.getSimpleName());
        PacketTranslator<P> wrapped = new PacketTranslator<>() {
            @Override
            public void translate(GeyserSession session, P packet) {
                var state = sessions.get(session);
                original.translate(session, state == null ? packet : mapper.apply(state, packet));
            }

            @Override
            public boolean shouldExecuteInEventLoop() {
                return original.shouldExecuteInEventLoop();
            }
        };
        registry.register(type, wrapped);
        restore.add(() -> {
            if (registry.get(type) == wrapped) registry.register(type, original);
        });
    }

    void close() {
        restore.forEach(Runnable::run);
        restore.clear();
    }
}
